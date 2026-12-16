package com.medsutra.clinical;
import org.springframework.security.access.prepost.PreAuthorize;
import com.medsutra.common.AuthUtil;
import com.medsutra.appointment.Appointment;
import com.medsutra.appointment.AppointmentRepository;
import com.medsutra.doctor.Doctor;
import com.medsutra.doctor.DoctorRepository;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/clinical")
@PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','DOCTOR')")
public class ClinicalWorkflowController {
    private final ClinicalWorkflowService service; private final AuthUtil auth; private final AppointmentRepository appointments; private final DoctorRepository doctors;
    public ClinicalWorkflowController(ClinicalWorkflowService service, AuthUtil auth, AppointmentRepository appointments, DoctorRepository doctors) { this.service=service; this.auth=auth; this.appointments=appointments; this.doctors=doctors; }
    @PostMapping("/appointments/{appointmentId}/complete")
    public ClinicalWorkflowService.ConsultationResult complete(Authentication authentication, @PathVariable Integer appointmentId, @RequestBody ClinicalWorkflowService.ConsultationRequest request) {
        Integer hospitalId=auth.hospitalId(authentication);
        Appointment appointment=appointments.findById(appointmentId).orElseThrow(() -> new IllegalArgumentException("Appointment not found"));
        if(!hospitalId.equals(appointment.getHospitalId())) throw new IllegalArgumentException("Not authorized");
        if("DOCTOR".equals(auth.role(authentication))) {
            String email=auth.email(authentication);
            Doctor doctor=doctors.findByHospitalIdAndEmailIgnoreCase(hospitalId,email).orElseThrow(() -> new IllegalArgumentException("Doctor profile is not linked to this staff account"));
            if(!doctor.getId().equals(appointment.getDoctorId())) throw new IllegalArgumentException("Doctor can only complete assigned appointments");
        }
        return service.completeConsultation(hospitalId, appointmentId, request);
    }
}
