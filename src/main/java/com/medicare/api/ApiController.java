package com.medicare.api;

import com.medicare.entity.Appointment;
import com.medicare.entity.Doctor;
import com.medicare.entity.Patient;
import com.medicare.repository.DoctorRepository;
import com.medicare.service.AppointmentService;
import com.medicare.service.PatientService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/** Small JSON endpoints used by the booking form, calendar and patient picker (all require login). */
@RestController
@RequestMapping("/api")
public class ApiController {
    private static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("HH:mm");

    private final DoctorRepository doctors;
    private final AppointmentService appointments;
    private final PatientService patients;

    public ApiController(DoctorRepository doctors, AppointmentService appointments, PatientService patients) {
        this.doctors = doctors;
        this.appointments = appointments;
        this.patients = patients;
    }

    @GetMapping("/doctors")
    public List<Map<String, Object>> doctorsByDepartment(@RequestParam Long departmentId) {
        return doctors.findByDepartmentIdAndActiveTrue(departmentId).stream().map(d -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", d.getId());
            m.put("name", d.getName());
            m.put("specialization", d.getSpecialization());
            m.put("fee", d.getConsultationFee());
            m.put("availability", d.getAvailability().name());
            return m;
        }).collect(Collectors.toList());
    }

    @GetMapping("/slots")
    public List<String> slots(@RequestParam Long doctorId, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                              @RequestParam(required = false) Long excludeId) {
        return appointments.availableSlots(doctorId, date, excludeId).stream().map(t -> t.format(HM)).collect(Collectors.toList());
    }

    @GetMapping("/calendar")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST','DOCTOR')")
    public List<Map<String, Object>> calendar(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                              @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                              @RequestParam(required = false) Long doctorId,
                                              @RequestParam(required = false) Long departmentId) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Appointment a : appointments.calendar(from, to, doctorId, departmentId)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", a.getId());
            m.put("code", a.getAppointmentCode());
            m.put("date", a.getAppointmentDate().toString());
            m.put("time", a.getAppointmentTime().format(HM));
            m.put("patient", a.getPatient().getFullName());
            m.put("patientId", a.getPatient().getId());
            m.put("patientCode", a.getPatient().getPatientCode());
            m.put("doctor", a.getDoctor().getName());
            m.put("department", a.getDepartment().getName());
            m.put("status", a.getStatus().name());
            m.put("reason", a.getReason());
            m.put("notes", a.getNotes());
            m.put("checkedIn", a.isCheckedIn());
            out.add(m);
        }
        return out;
    }

    @GetMapping("/patients/search")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    public List<Map<String, Object>> searchPatients(@RequestParam String q) {
        if (q.trim().length() < 2) return List.of();
        return patients.quickSearch(q).stream().map((Patient p) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", p.getId());
            m.put("code", p.getPatientCode());
            m.put("name", p.getFullName());
            m.put("phone", p.getPhone());
            return m;
        }).collect(Collectors.toList());
    }
}
