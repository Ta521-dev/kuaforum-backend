package com.kuaforum.backend;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AppointmentRepository extends JpaRepository<Appointment, Integer> {
    List<Appointment> findBySalonIdOrderByAppointmentTimeDesc(Integer salonId);
    List<Appointment> findByCustomerIdOrderByAppointmentTimeDesc(Integer customerId);
}