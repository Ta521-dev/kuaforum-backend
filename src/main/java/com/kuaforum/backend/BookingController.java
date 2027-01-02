package com.kuaforum.backend;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "*")
public class BookingController {

    private final AppointmentRepository appointmentRepository;
    private final SalonRepository salonRepository;
    private final ServiceRepository serviceRepository;
    private final UserRepository userRepository;

    public BookingController(
            AppointmentRepository appointmentRepository,
            SalonRepository salonRepository,
            ServiceRepository serviceRepository,
            UserRepository userRepository
    ) {
        this.appointmentRepository = appointmentRepository;
        this.salonRepository = salonRepository;
        this.serviceRepository = serviceRepository;
        this.userRepository = userRepository;
    }

    // 1) قائمة الصالونات
    @GetMapping("/salons")
    public ResponseEntity<?> getAllSalons() {
        List<Salon> salons = salonRepository.findAll();
        ArrayList<Object> result = new ArrayList<>();

        for (Salon salon : salons) {
            Map<String, Object> m = new HashMap<>();
            m.put("id", salon.getId());
            m.put("shopName", salon.getShopName());
            m.put("address", salon.getAddress());
            m.put("latitude", salon.getLatitude());
            m.put("longitude", salon.getLongitude());
            m.put("imageUrl", salon.getImageUrl());
            m.put("galleryUrls", salon.getGalleryUrls());
            m.put("loyaltyEnabled", salon.getLoyaltyEnabled());

            if (salon.getOwner() != null) {
                m.put("ownerName", salon.getOwner().getFirstName() + " " + salon.getOwner().getLastName());
                m.put("phone", salon.getOwner().getPhone());
            }

            result.add(m);
        }
        return ResponseEntity.ok(result);
    }

    // 2) إضافة خدمة جديدة
    @PostMapping("/services")
    public ResponseEntity<?> addService(@RequestBody Map<String, Object> body) {
        try {
            Integer salonId = Integer.valueOf(body.get("salonId").toString());
            Salon salon = salonRepository.findById(salonId).orElse(null);
            if (salon == null) {
                return ResponseEntity.badRequest().body(Map.of("error", "الصالون غير موجود"));
            }

            ServiceEntity service = new ServiceEntity();
            service.setSalon(salon);
            service.setName(body.get("name").toString());
            service.setPrice(new BigDecimal(body.get("price").toString()));
            service.setDurationMinutes(Integer.valueOf(body.get("durationMinutes").toString()));

            ServiceEntity saved = serviceRepository.save(service);
            return ResponseEntity.ok(saved);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", "تعذّر إضافة الخدمة: " + e.getMessage()));
        }
    }

    // 3) تعديل خدمة موجودة
    @PutMapping("/services/{id}")
    public ResponseEntity<?> updateService(@PathVariable Integer id, @RequestBody Map<String, Object> body) {
        try {
            var opt = serviceRepository.findById(id);
            if (opt.isEmpty()) {
                return ResponseEntity.notFound().build();
            }
            ServiceEntity service = opt.get();
            if (body.get("name") != null) service.setName(body.get("name").toString());
            if (body.get("price") != null) service.setPrice(new BigDecimal(body.get("price").toString()));
            if (body.get("durationMinutes") != null) {
                service.setDurationMinutes(Integer.valueOf(body.get("durationMinutes").toString()));
            }
            ServiceEntity updated = serviceRepository.save(service);
            return ResponseEntity.ok(updated);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", "تعذّر تعديل الخدمة: " + e.getMessage()));
        }
    }

    // 4) حذف خدمة
    @DeleteMapping("/services/{id}")
    public ResponseEntity<?> deleteService(@PathVariable Integer id) {
        try {
            if (!serviceRepository.existsById(id)) {
                return ResponseEntity.notFound().build();
            }
            serviceRepository.deleteById(id);
            return ResponseEntity.ok(Map.of("message", "تم حذف الخدمة بنجاح"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", "لا يمكن حذف هذه الخدمة لأنها مرتبطة بمواعيد حالية."));
        }
    }

    // 5) خدمات صالون معين
    @GetMapping("/salons/{salonId}/services")
    public ResponseEntity<?> getSalonServices(@PathVariable Integer salonId) {
        List<ServiceEntity> services = serviceRepository.findBySalonId(salonId);
        return ResponseEntity.ok(services);
    }

    // 6) جلب الساعات المحجوزة ليوم معين (لمنع التكرار في الواجهة)
    @GetMapping("/salons/{salonId}/booked-slots")
    public ResponseEntity<?> getBookedSlots(@PathVariable Integer salonId, @RequestParam String date) {
        LocalDate targetDate = LocalDate.parse(date);
        List<Appointment> appointments = appointmentRepository.findBySalonIdOrderByAppointmentTimeDesc(salonId);
        ArrayList<String> bookedHours = new ArrayList<>();

        for (Appointment a : appointments) {
            if (a.getAppointmentTime() != null
                    && a.getAppointmentTime().toLocalDate().equals(targetDate)
                    && !"cancelled".equalsIgnoreCase(a.getStatus())) {
                String hour = String.format("%02d:00", a.getAppointmentTime().getHour());
                bookedHours.add(hour);
            }
        }
        return ResponseEntity.ok(bookedHours);
    }

    // 7) إنشاء حجز جديد (مع منع حجز نفس الساعة مرتين + حماية من القيم الفارغة)
    @PostMapping("/appointments")
    public ResponseEntity<?> createAppointment(@RequestBody Map<String, Object> body) {
        try {
            if (body.get("customerId") == null || body.get("salonId") == null
                    || body.get("serviceId") == null || body.get("appointmentTime") == null) {
                return ResponseEntity.badRequest().body(Map.of("error", "بيانات الحجز غير مكتملة (معرّف الزبون أو الصالون مفقود)"));
            }

            Integer customerId = Integer.valueOf(body.get("customerId").toString());
            Integer salonId = Integer.valueOf(body.get("salonId").toString());
            Integer serviceId = Integer.valueOf(body.get("serviceId").toString());
            LocalDateTime requestedTime = LocalDateTime.parse(body.get("appointmentTime").toString());

            User customer = userRepository.findById(customerId).orElse(null);
            Salon salon = salonRepository.findById(salonId).orElse(null);
            ServiceEntity service = serviceRepository.findById(serviceId).orElse(null);

            if (customer == null || salon == null || service == null) {
                return ResponseEntity.badRequest().body(Map.of("error", "بيانات الحجز غير مكتملة"));
            }

            // التحقق من عدم وجود حجز آخر بنفس الوقت لنفس الصالون (غير ملغي)
            List<Appointment> existing = appointmentRepository.findBySalonIdOrderByAppointmentTimeDesc(salonId);
            for (Appointment a : existing) {
                if (a.getAppointmentTime() != null
                        && a.getAppointmentTime().equals(requestedTime)
                        && !"cancelled".equalsIgnoreCase(a.getStatus())) {
                    return ResponseEntity.badRequest().body(
                            Map.of("error", "هذا الموعد محجوز بالفعل، يرجى اختيار ساعة أخرى.")
                    );
                }
            }

            Appointment appointment = new Appointment();
            appointment.setCustomer(customer);
            appointment.setSalon(salon);
            appointment.setService(service);
            appointment.setAppointmentTime(requestedTime);
            appointment.setStatus("pending");

            Appointment saved = appointmentRepository.save(appointment);
            return ResponseEntity.ok(saved);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", "تعذّر إنشاء الحجز: " + e.getMessage()));
        }
    }

    // 8) مواعيد الحلاق (تمت إضافة customerId هنا لإصلاح زر ختم الولاء اليدوي)
    @GetMapping("/salons/{salonId}/appointments")
    public ResponseEntity<?> getSalonAppointments(@PathVariable Integer salonId) {
        List<Appointment> appointments = appointmentRepository.findBySalonIdOrderByAppointmentTimeDesc(salonId);
        ArrayList<Object> result = new ArrayList<>();

        for (Appointment a : appointments) {
            Map<String, Object> m = new HashMap<>();
            m.put("id", a.getId());
            m.put("status", a.getStatus());
            m.put("appointmentTime", a.getAppointmentTime());

            if (a.getCustomer() != null) {
                m.put("customerId", a.getCustomer().getId());
                m.put("customerName", a.getCustomer().getFirstName() + " " + a.getCustomer().getLastName());
                m.put("customerPhone", a.getCustomer().getPhone());
            }

            if (a.getService() != null) {
                m.put("serviceName", a.getService().getName());
                m.put("price", a.getService().getPrice());
            }

            result.add(m);
        }
        return ResponseEntity.ok(result);
    }

    // 9) مواعيد الزبون (تمت إضافة salonId هنا لعمل بطاقة الولاء وإعادة الحجز بدقة)
    @GetMapping("/customers/{customerId}/appointments")
    public ResponseEntity<?> getCustomerAppointments(@PathVariable Integer customerId) {
        List<Appointment> appointments = appointmentRepository.findByCustomerIdOrderByAppointmentTimeDesc(customerId);
        ArrayList<Object> result = new ArrayList<>();

        for (Appointment a : appointments) {
            Map<String, Object> m = new HashMap<>();
            m.put("id", a.getId());
            m.put("status", a.getStatus());
            m.put("appointmentTime", a.getAppointmentTime());

            if (a.getSalon() != null) {
                m.put("salonId", a.getSalon().getId());
                m.put("salonName", a.getSalon().getShopName());
                m.put("salonAddress", a.getSalon().getAddress());
            }

            if (a.getService() != null) {
                m.put("serviceName", a.getService().getName());
                m.put("price", a.getService().getPrice());
            }

            result.add(m);
        }
        return ResponseEntity.ok(result);
    }

    // 10) تحديث حالة الموعد
    @PutMapping("/appointments/{id}/status")
    public ResponseEntity<?> updateStatus(@PathVariable Integer id, @RequestBody Map<String, String> body) {
        var opt = appointmentRepository.findById(id);
        if (opt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Appointment appointment = opt.get();
        appointment.setStatus(body.get("status"));
        Appointment updated = appointmentRepository.save(appointment);
        return ResponseEntity.ok(updated);
    }
}
