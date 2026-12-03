package com.medicare;

import com.medicare.entity.Invoice;
import com.medicare.entity.InvoiceItem;
import com.medicare.enums.ChargeType;
import com.medicare.enums.PaymentStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Plain unit test (no database needed) for the server-side invoice maths. */
class InvoiceCalculationTest {

    private InvoiceItem item(Invoice inv, String desc, int qty, String price) {
        InvoiceItem i = new InvoiceItem();
        i.setInvoice(inv);
        i.setDescription(desc);
        i.setType(ChargeType.OTHER);
        i.setQuantity(qty);
        i.setUnitPrice(new BigDecimal(price));
        i.calculate();
        return i;
    }

    @Test
    void totalsAreCalculatedFromLineItems() {
        Invoice inv = new Invoice();
        inv.getItems().add(item(inv, "Consultation", 1, "500"));
        inv.getItems().add(item(inv, "Medicine", 2, "175"));
        inv.setDiscount(new BigDecimal("50"));
        inv.recalculate(new BigDecimal("10"));
        assertEquals(new BigDecimal("850.00"), inv.getSubtotal());
        assertEquals(new BigDecimal("80.00"), inv.getTax());      // 10% of (850 - 50)
        assertEquals(new BigDecimal("880.00"), inv.getTotal());
    }

    @Test
    void statusFollowsPayments() {
        Invoice inv = new Invoice();
        inv.getItems().add(item(inv, "Room", 1, "1000"));
        inv.recalculate(BigDecimal.ZERO);
        assertEquals(PaymentStatus.PENDING, inv.getStatus());
        inv.setPaidAmount(new BigDecimal("400"));
        inv.refreshStatus();
        assertEquals(PaymentStatus.PARTIALLY_PAID, inv.getStatus());
        assertEquals(new BigDecimal("600.00"), inv.getBalance());
        inv.setPaidAmount(new BigDecimal("1000"));
        inv.refreshStatus();
        assertEquals(PaymentStatus.PAID, inv.getStatus());
    }
}
