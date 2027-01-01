package com.kuaforum.backend;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/auth")
@CrossOrigin(origins = "*")
public class AuthController {

    private final UserRepository userRepository;
    private final SalonRepository salonRepository;

    public AuthController(UserRepository userRepository, SalonRepository salonRepository) {
        this.userRepository = userRepository;
        this.salonRepository = salonRepository;
    }

    // 1. تسجيل حساب حلاق جديد (مع اسم المحل والعنوان والموقع الجغرافي وفترة تجريبية 30 يوماً)
    @PostMapping("/register-barber")
    public ResponseEntity<?> registerBarber(@RequestBody Map<String, Object> body) {
        String email = (String) body.get("email");
        String password = (String) body.get("password");
        String confirmPassword = (String) body.get("confirmPassword");
        String shopName = (String) body.get("shopName");
        String address = (String) body.get("address");

        if (password == null || !password.equals(confirmPassword)) {
            return ResponseEntity.badRequest().body(Map.of("error", "كلمة السر وتأكيدها غير متطابقين"));
        }
        if (userRepository.existsByEmail(email)) {
            return ResponseEntity.badRequest().body(Map.of("error", "البريد الإلكتروني مسجل مسبقاً"));
        }
        if (shopName == null || shopName.isBlank() || address == null || address.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "اسم المحل وعنوانه مطلوبان للحلاق"));
        }

        // حفظ الحلاق في جدول users
        User user = new User();
        user.setFirstName((String) body.get("firstName"));
        user.setLastName((String) body.get("lastName"));
        user.setPhone((String) body.get("phone"));
        user.setEmail(email);
        user.setPasswordHash(password); // سنضيف تشفير BCrypt لاحقاً
        user.setRole("barber");
        user.setAddress(address);
        User savedUser = userRepository.save(user);

        // حفظ المحل في جدول salons مع الإحداثيات وفترة تجريبية 30 يوماً مجاناً
        Salon salon = new Salon();
        salon.setOwner(savedUser);
        salon.setShopName(shopName);
        salon.setAddress(address);
        salon.setIsPro(false);
        salon.setSubscriptionEndDate(LocalDate.now().plusDays(30));

        if (body.get("latitude") != null && !body.get("latitude").toString().isBlank()) {
            salon.setLatitude(Double.valueOf(body.get("latitude").toString()));
        }
        if (body.get("longitude") != null && !body.get("longitude").toString().isBlank()) {
            salon.setLongitude(Double.valueOf(body.get("longitude").toString()));
        }

        Salon savedSalon = salonRepository.save(salon);

        Map<String, Object> response = new HashMap<>();
        response.put("message", "تم إنشاء حساب الحلاق والمحل بنجاح مع 30 يوماً مجانياً");
        response.put("userId", savedUser.getId());
        response.put("salonId", savedSalon.getId());
        response.put("shopName", savedSalon.getShopName());
        response.put("latitude", savedSalon.getLatitude());
        response.put("longitude", savedSalon.getLongitude());
        response.put("isPro", savedSalon.getIsPro());
        response.put("subscriptionEndDate", savedSalon.getSubscriptionEndDate());
        response.put("isSubscriptionActive", savedSalon.isSubscriptionActive());
        return ResponseEntity.status(201).body(response);
    }

    // 2. تسجيل حساب زبون جديد (بدون اسم محل)
    @PostMapping("/register-customer")
    public ResponseEntity<?> registerCustomer(@RequestBody Map<String, String> body) {
        String email = body.get("email");
        String password = body.get("password");
        String confirmPassword = body.get("confirmPassword");

        if (password == null || !password.equals(confirmPassword)) {
            return ResponseEntity.badRequest().body(Map.of("error", "كلمة السر وتأكيدها غير متطابقين"));
        }
        if (userRepository.existsByEmail(email)) {
            return ResponseEntity.badRequest().body(Map.of("error", "البريد الإلكتروني مسجل مسبقاً"));
        }

        User user = new User();
        user.setFirstName(body.get("firstName"));
        user.setLastName(body.get("lastName"));
        user.setPhone(body.get("phone"));
        user.setEmail(email);
        user.setPasswordHash(password);
        user.setRole("customer");
        user.setAddress(body.get("address"));
        User savedUser = userRepository.save(user);

        Map<String, Object> response = new HashMap<>();
        response.put("message", "تم إنشاء حساب الزبون بنجاح");
        response.put("userId", savedUser.getId());
        return ResponseEntity.status(201).body(response);
    }

    // 3. تسجيل الدخول الموحد (للحلاقين والزبائن)
    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody Map<String, String> body) {
        String email = body.get("email");
        String password = body.get("password");

        Optional<User> userOpt = userRepository.findByEmail(email);
        if (userOpt.isEmpty() || !userOpt.get().getPasswordHash().equals(password)) {
            return ResponseEntity.status(401).body(Map.of("error", "البريد الإلكتروني أو كلمة السر غير صحيحة"));
        }

        User user = userOpt.get();
        Map<String, Object> response = new HashMap<>();
        response.put("message", "تم تسجيل الدخول بنجاح");
        response.put("userId", user.getId());
        response.put("firstName", user.getFirstName());
        response.put("lastName", user.getLastName());
        response.put("role", user.getRole());

        // إذا كان المستخدم حلاقاً، نُرجع اسم محله وعنوانه وموقعه وحالة اشتراكه
        if ("barber".equals(user.getRole())) {
            salonRepository.findByOwnerId(user.getId()).ifPresent(salon -> {
                response.put("salonId", salon.getId());
                response.put("shopName", salon.getShopName());
                response.put("shopAddress", salon.getAddress());
                response.put("latitude", salon.getLatitude());
                response.put("longitude", salon.getLongitude());
                response.put("isPro", salon.getIsPro());
                response.put("subscriptionEndDate", salon.getSubscriptionEndDate());
                response.put("isSubscriptionActive", salon.isSubscriptionActive());
            });
        }

        return ResponseEntity.ok(response);
    }
}
