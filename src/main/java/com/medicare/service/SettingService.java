package com.medicare.service;

import com.medicare.entity.Setting;
import com.medicare.repository.SettingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/** Simple key/value hospital settings stored in the database. */
@Service
public class SettingService {
    public static final String HOSPITAL_NAME = "hospital.name";
    public static final String HOSPITAL_ADDRESS = "hospital.address";
    public static final String HOSPITAL_PHONE = "hospital.phone";
    public static final String TAX_PERCENT = "billing.taxPercent";
    public static final String BOOKING_DAYS = "appointments.bookingDaysAhead";

    private final SettingRepository repo;

    public SettingService(SettingRepository repo) { this.repo = repo; }

    @Transactional(readOnly = true)
    public String get(String key, String def) {
        return repo.findById(key).map(Setting::getValue).orElse(def);
    }

    @Transactional
    public void set(String key, String value) {
        repo.save(new Setting(key, value));
    }

    public String hospitalName() { return get(HOSPITAL_NAME, "MediCare Hospital"); }
    public String hospitalAddress() { return get(HOSPITAL_ADDRESS, ""); }
    public String hospitalPhone() { return get(HOSPITAL_PHONE, ""); }
    public BigDecimal taxPercent() { return new BigDecimal(get(TAX_PERCENT, "0")); }
    public int bookingDaysAhead() { return Integer.parseInt(get(BOOKING_DAYS, "60")); }

    @Transactional(readOnly = true)
    public com.medicare.dto.SettingsForm current() {
        com.medicare.dto.SettingsForm f = new com.medicare.dto.SettingsForm();
        f.setHospitalName(hospitalName());
        f.setHospitalAddress(hospitalAddress());
        f.setHospitalPhone(hospitalPhone());
        f.setTaxPercent(taxPercent());
        f.setBookingDaysAhead(bookingDaysAhead());
        return f;
    }

    @Transactional
    public void save(com.medicare.dto.SettingsForm f) {
        set(HOSPITAL_NAME, f.getHospitalName().trim());
        set(HOSPITAL_ADDRESS, f.getHospitalAddress() == null ? "" : f.getHospitalAddress());
        set(HOSPITAL_PHONE, f.getHospitalPhone() == null ? "" : f.getHospitalPhone());
        set(TAX_PERCENT, f.getTaxPercent().toPlainString());
        set(BOOKING_DAYS, String.valueOf(f.getBookingDaysAhead()));
    }

}
