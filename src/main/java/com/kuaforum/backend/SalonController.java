package com.kuaforum.backend;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/salons")
@CrossOrigin(origins = "*")
public class SalonController {

    private final SalonRepository salonRepository;
    private final UserRepository userRepository;
    private final SupabaseStorageService supabaseStorageService;

    public SalonController(
            SalonRepository salonRepository,
            UserRepository userRepository,
            SupabaseStorageService supabaseStorageService
    ) {
        this.salonRepository = salonRepository;
        this.userRepository = userRepository;
        this.supabaseStorageService = supabaseStorageService;
    }

    @PostMapping(value = "/{salonId}/photos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> uploadSalonPhoto(
            @PathVariable Integer salonId,
            @RequestParam("userId") Integer userId,
            @RequestParam("file") MultipartFile file
    ) {
        try {
            User user = userRepository.findById(userId).orElse(null);
            if (user == null || !"barber".equalsIgnoreCase(user.getRole())) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of("error", "الصلاحية للحلاقين فقط."));
            }

            Salon salon = salonRepository.findById(salonId).orElse(null);
            if (salon == null) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("error", "الصالون غير موجود."));
            }
            if (salon.getOwner() == null || !salon.getOwner().getId().equals(userId)) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of("error", "لا يمكنك رفع صور لصالون لا تملكه."));
            }

            String publicUrl = supabaseStorageService.uploadSalonPhoto(salonId, file);

            if (salon.getImageUrl() == null || salon.getImageUrl().isBlank()) {
                salon.setImageUrl(publicUrl);
            }
            salon.getGalleryUrls().add(publicUrl);
            salonRepository.save(salon);

            return ResponseEntity.ok(Map.of(
                    "message", "تم رفع الصورة بنجاح",
                    "url", publicUrl,
                    "imageUrl", salon.getImageUrl(),
                    "galleryUrls", salon.getGalleryUrls()
            ));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "فشل رفع الصورة: " + e.getMessage()));
        }
    }

    @DeleteMapping("/{salonId}/photos")
    public ResponseEntity<?> deleteSalonPhoto(
            @PathVariable Integer salonId,
            @RequestParam("userId") Integer userId,
            @RequestParam("url") String photoUrl
    ) {
        try {
            User user = userRepository.findById(userId).orElse(null);
            if (user == null || !"barber".equalsIgnoreCase(user.getRole())) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of("error", "الصلاحية للحلاقين فقط."));
            }

            Salon salon = salonRepository.findById(salonId).orElse(null);
            if (salon == null) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("error", "الصالون غير موجود."));
            }
            if (salon.getOwner() == null || !salon.getOwner().getId().equals(userId)) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of("error", "لا يمكنك حذف صور لصالون لا تملكه."));
            }

            List<String> gallery = salon.getGalleryUrls() != null
                    ? new ArrayList<>(salon.getGalleryUrls())
                    : new ArrayList<>();

            boolean removed = gallery.remove(photoUrl);
            if (!removed) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                        .body(Map.of("error", "الصورة غير موجودة في المعرض."));
            }

            salon.setGalleryUrls(gallery);

            if (photoUrl.equals(salon.getImageUrl())) {
                salon.setImageUrl(gallery.isEmpty() ? null : gallery.get(0));
            }

            salonRepository.save(salon);

            return ResponseEntity.ok(Map.of(
                    "message", "تم حذف الصورة بنجاح",
                    "imageUrl", salon.getImageUrl() != null ? salon.getImageUrl() : "",
                    "galleryUrls", salon.getGalleryUrls()
            ));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "فشل حذف الصورة: " + e.getMessage()));
        }
    }

    // === دالة جديدة لتفعيل وتمديد الاشتراك يدوياً (شهري 30 يوماً أو سنوي 365 يوماً) ===
    @PutMapping("/{salonId}/extend-subscription")
    public ResponseEntity<?> extendSubscription(
            @PathVariable Integer salonId,
            @RequestParam(defaultValue = "30") int days
    ) {
        Salon salon = salonRepository.findById(salonId).orElse(null);
        if (salon == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "الصالون غير موجود."));
        }

        LocalDate baseDate = (salon.getSubscriptionEndDate() != null
                && salon.getSubscriptionEndDate().isAfter(LocalDate.now()))
                ? salon.getSubscriptionEndDate()
                : LocalDate.now();

        salon.setIsPro(true);
        salon.setSubscriptionEndDate(baseDate.plusDays(days));
        salonRepository.save(salon);

        return ResponseEntity.ok(Map.of(
                "message", "تم تمديد الاشتراك بنجاح",
                "salonId", salon.getId(),
                "isPro", salon.getIsPro(),
                "subscriptionEndDate", salon.getSubscriptionEndDate().toString()
        ));
    }
}
