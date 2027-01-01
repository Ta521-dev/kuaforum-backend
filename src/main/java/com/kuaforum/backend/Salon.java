package com.kuaforum.backend;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "salons")
public class Salon {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    // ربط الصالون بصاحب المحل (الحلاق)
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    @Column(name = "shop_name", nullable = false)
    private String shopName;

    @Column(nullable = false)
    private String address;

    private Double latitude;
    private Double longitude;

    // === الحقول الخاصة بالصور والولاء ===
    @Column(name = "image_url")
    private String imageUrl;

    @Column(name = "gallery_urls", columnDefinition = "text[]")
    private List<String> galleryUrls = new ArrayList<>();

    @Column(name = "loyalty_enabled")
    private Boolean loyaltyEnabled = false;

    // === حقول الاشتراك الجديدة (Freemium / Pro) ===
    @Column(name = "is_pro")
    private Boolean isPro = false;

    @Column(name = "subscription_end_date")
    private LocalDate subscriptionEndDate;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    // === Getters & Setters ===

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public User getOwner() {
        return owner;
    }

    public void setOwner(User owner) {
        this.owner = owner;
    }

    public String getShopName() {
        return shopName;
    }

    public void setShopName(String shopName) {
        this.shopName = shopName;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public Double getLatitude() {
        return latitude;
    }

    public void setLatitude(Double latitude) {
        this.latitude = latitude;
    }

    public Double getLongitude() {
        return longitude;
    }

    public void setLongitude(Double longitude) {
        this.longitude = longitude;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }

    public List<String> getGalleryUrls() {
        if (galleryUrls == null) {
            galleryUrls = new ArrayList<>();
        }
        return galleryUrls;
    }

    public void setGalleryUrls(List<String> galleryUrls) {
        this.galleryUrls = galleryUrls != null ? galleryUrls : new ArrayList<>();
    }

    public Boolean getLoyaltyEnabled() {
        return loyaltyEnabled != null ? loyaltyEnabled : false;
    }

    public void setLoyaltyEnabled(Boolean loyaltyEnabled) {
        this.loyaltyEnabled = loyaltyEnabled;
    }

    public Boolean getIsPro() {
        return isPro != null ? isPro : false;
    }

    public void setIsPro(Boolean isPro) {
        this.isPro = isPro;
    }

    public LocalDate getSubscriptionEndDate() {
        return subscriptionEndDate;
    }

    public void setSubscriptionEndDate(LocalDate subscriptionEndDate) {
        this.subscriptionEndDate = subscriptionEndDate;
    }

    // دالة مساعدة تتحقق هل الصالون فعّال حالياً (تجريبي أو مدفوع)
    public boolean isSubscriptionActive() {
        if (subscriptionEndDate == null) {
            return true; // للصالونات القديمة المسجلة قبل هذا التحديث
        }
        return !LocalDate.now().isAfter(subscriptionEndDate);
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
