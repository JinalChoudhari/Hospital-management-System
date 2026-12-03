# MediCare – Hospital Management System

Role-based hospital management web app (educational project) built with **Java 17, Spring Boot 3.2, Spring Security,
Spring Data JPA/Hibernate, MySQL, Thymeleaf, HTML, CSS and JavaScript**. Teal-and-white UI, two-level horizontal top
navigation (no sidebar), four roles: **Admin, Doctor, Receptionist, Patient**.

---------------------------------------------------------------------------------------------------
## 1. What you need installed

| Tool | Version | Notes |
|------|---------|-------|
| JDK | 17 or newer | IntelliJ can download one: *File > Project Structure > SDK > Add SDK > Download JDK > 17* |
| MySQL Server | 8.x | Must be running on `localhost:3306` |
| IntelliJ IDEA | Community or Ultimate | Maven is bundled – nothing else to install |
| Internet (first run) | – | Maven downloads dependencies. Pages also load Google Fonts and Chart.js from a CDN |

## 2. Open the project in IntelliJ IDEA

1. Unzip `medicare-hms.zip`.
2. IntelliJ: **File > Open…** and choose the **`medicare-hms`** folder (the one containing `pom.xml`). Choose *Open as Project* and *Trust Project*.
3. Wait for the bottom-right progress bar (“Resolving Maven dependencies”) to finish.
4. **Lombok:** the project uses Lombok (`@Getter/@Setter`). IntelliJ normally shows a pop-up *“Enable annotation processing”* –
   click **Enable**. If you missed it: **Settings > Build, Execution, Deployment > Compiler > Annotation Processors >
   tick “Enable annotation processing”**, then *Build > Rebuild Project*.
5. Set the project SDK: **File > Project Structure > Project > SDK = 17** (language level 17).

## 3. Database (a NEW dedicated database – your other projects are untouched)

The app uses its own database called **`medicare_hms`**. It is created automatically on first start
(`createDatabaseIfNotExist=true`) and tables are created by Hibernate (`ddl-auto=update`). It never touches other databases.

Just tell the app your MySQL login. Either edit `src/main/resources/application.properties`:

```properties
spring.datasource.username=root
spring.datasource.password=YOUR_MYSQL_PASSWORD
```

or (nicer – keeps secrets out of code) set environment variables in IntelliJ:
**Run > Edit Configurations > MediCareApplication > Environment variables**
`DB_USERNAME=root;DB_PASSWORD=yourpassword;DB_NAME=medicare_hms`

> Optional: create the DB yourself first with `CREATE DATABASE medicare_hms CHARACTER SET utf8mb4;`

## 4. Run

Open `src/main/java/com/medicare/MediCareApplication.java` and click the green ▶ next to `main`
(or from a terminal: `mvn spring-boot:run`). When you see *“Started MediCareApplication”*, open
**http://localhost:8080**

On the very first run the app inserts **fictional demo data** (departments, 7 doctors, 8 patients, rooms/beds, medicines
with batches, lab tests, appointments, an admission, an invoice, notifications). Turn this off with
`medicare.seed-demo-data=false` in `application.properties`.

## 5. Demo logins

| Role | Email | Password |
|------|-------|----------|
| Admin | `admin@medicare.com` | `Admin@123` |
| Admin (pharmacy/lab) | `admin2@medicare.com` | `Admin@123` |
| Doctor (Cardiology) | `doctor1@medicare.com` … `doctor7@medicare.com` | `Doctor@123` |
| Receptionist | `reception@medicare.com` / `reception2@medicare.com` | `Reception@123` |
| Patient | `patient1@medicare.com`, `patient2@medicare.com` | `Patient@123` |

(Remove the “Demo accounts” box from `templates/auth/login.html` before showing the app to others.)

## 6. Try the main workflow (≈ 5 minutes)

1. **Receptionist** → *Register patient* (tick “create portal login”) → *Book appointment* (department → doctor → date → slot). Try booking the same slot twice: it is refused.
2. **Doctor** (`doctor1`) → *Patient queue* → *Start consultation*: notes, prescription rows, tick lab tests → Save. Appointment becomes **Completed**, a bill line is added, the patient gets notifications.
3. **Admin** → *Services > Pharmacy > Dispense*: stock is reduced (earliest expiry first), a pharmacy charge is added to the bill. *Services > Laboratory*: Start → Enter result.
4. **Doctor** → *Lab results* → *Mark as reviewed*: the report now appears for the patient.
5. **Receptionist/Admin** → *Billing*: open the invoice, record a partial payment, print the invoice/receipt.
6. **Receptionist** → *Admit patient* to a free bed → **Doctor/Admin** *Discharge*: bed is released, room charge billed.
7. Watch the 🔔 bell for each role – notifications are stored in MySQL, show unread counts, link to the right page and can be marked read.
8. **Admin** → *Reports*: charts, tables, CSV export; *Audit log*; *Settings*.

## 7. What is implemented (mapped to the synopsis)

* **Auth & users** – BCrypt, role-based redirect to dashboards, activate/deactivate (signed-out immediately), change password, CSRF, server-side `@PreAuthorize` on every controller.
* **Patients** – registration with unique IDs (`PAT000001`), search/filter/sort/pagination, tabbed profile (Overview, Appointments, Medical History, Prescriptions, Lab Reports, Billing, Admissions). Receptionists do not see clinical tabs; doctors only see their own patients; patients only themselves.
* **Doctors / Departments** – cards + table view, fees, working days/hours/slot length, availability (Available/Busy/On leave), doctor-owned schedule page, performance tab.
* **Appointments** – calendar-first (day/week/month) with side panel, filters, list view, slot generation, **double-booking prevention** (row lock + re-check), reschedule, cancel, confirm, check-in, complete, reminders.
* **Consultations & prescriptions** – notes, diagnosis, prescription rows, lab recommendations, print-friendly prescription.
* **Admissions & beds** – visual room/bed map with colours, bed filters, admit, progress notes, discharge summary (printable), automatic bed release, room charges.
* **Pharmacy** – catalogue, batches, expiry, low-stock, stock movements, adjustments, dispensing (FEFO, never expired batches, all-or-nothing transaction).
* **Laboratory** – test catalogue, request queue with status progression, result text or PDF/PNG/JPG upload, doctor review, patient visibility after review.
* **Billing** – itemised invoices built automatically from consultations, labs, pharmacy and rooms; discount (admin), configurable tax, full/partial payments, overpayment blocked, print invoice & receipt.
* **Staff, reports, settings, audit log**, in-app **notifications** for all four roles (appointments, prescriptions, lab, admissions, billing, payments, inventory alerts, registrations, reminders).

## 8. Project structure

```
src/main/java/com/medicare
  config/       SecurityConfig, ActiveUserFilter, GlobalModelAdvice (header data), DataSeeder
  controller/   MVC controllers (thin: request in -> service -> view)
  api/          small JSON endpoints (slots, doctors, calendar, patient search)
  service/      business rules + @Transactional workflows (Billing, Appointment, Pharmacy, ...)
  repository/   Spring Data JPA interfaces
  entity/       JPA entities (users, patients, doctors, appointments, ... audit_logs)
  dto/          form objects with Bean Validation
  enums/        status values from Appendix B
  exception/    BusinessException + handler (shows a toast and returns to the page)
src/main/resources
  templates/    Thymeleaf pages; fragments/layout.html = header + 2-level nav + toasts
  static/css    app.css (teal & white design system)   static/js  app.js (calendar, pickers, charts...)
```
Reading order for beginners: `entity` → `repository` → `service/AppointmentService` → `controller/AppointmentController` → `templates/appointments/book.html`.

## 9. Good to know / limitations

* Educational demo – **not** production-ready (see synopsis §3.3): add HTTPS, hardened infrastructure, backups, monitoring, privacy/legal review.
* Uploaded lab files are stored in `./uploads/lab-results` (ignored by git) and served only to authorised users.
* Pharmacist/Nurse are not separate roles (per the synopsis); Admin handles pharmacy and lab processing.
* Emails/SMS and payment gateways are out of scope; notifications are in-app only.
* Charts need internet (Chart.js CDN).

## 10. Troubleshooting

| Problem | Fix |
|---------|-----|
| `Access denied for user 'root'` | Wrong MySQL password – edit `application.properties` or env variables |
| `Communications link failure` | MySQL is not running / not on port 3306 |
| Red `getXxx()` / `setXxx()` in IntelliJ, “cannot find symbol” | Enable Lombok annotation processing (step 2.4) and rebuild |
| `Port 8080 was already in use` | Add `server.port=8081` to `application.properties` |
| Start fresh | Stop the app, run `DROP DATABASE medicare_hms;`, start again (demo data is re-created) |
| Run tests | `mvn test` (only a pure unit test; no database needed) |
