package com.armshop.arm.service;

import com.armshop.arm.dto.CouponRequest;
import com.armshop.arm.dto.CouponResponse;
import com.armshop.arm.exception.ConflictException;
import com.armshop.arm.exception.ResourceNotFoundException;
import com.armshop.arm.model.Coupon;
import com.armshop.arm.repository.CouponRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.RoundingMode;
import java.util.List;

@Service
public class CouponService {

    private final CouponRepository couponRepository;

    public CouponService(CouponRepository couponRepository) {
        this.couponRepository = couponRepository;
    }

    @Transactional(readOnly = true)
    public List<CouponResponse> getAll() {
        return couponRepository.findAll().stream().map(CouponResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public CouponResponse getById(Long id) {
        return CouponResponse.from(find(id));
    }

    @Transactional
    public CouponResponse create(CouponRequest request) {
        String code = request.code().trim().toUpperCase();
        if (couponRepository.existsByCodeIgnoreCase(code)) {
            throw new ConflictException("Coupon code already exists");
        }

        Coupon coupon = new Coupon();
        coupon.setCode(code);
        apply(coupon, request);
        return CouponResponse.from(couponRepository.save(coupon));
    }

    @Transactional
    public CouponResponse update(Long id, CouponRequest request) {
        Coupon coupon = find(id);
        String code = request.code().trim().toUpperCase();

        couponRepository.findByCodeIgnoreCase(code)
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new ConflictException("Coupon code already exists");
                });

        coupon.setCode(code);
        apply(coupon, request);
        return CouponResponse.from(couponRepository.save(coupon));
    }

    @Transactional
    public void delete(Long id) {
        couponRepository.delete(find(id));
    }

    private void apply(Coupon coupon, CouponRequest request) {
        coupon.setDescription(request.description());
        coupon.setDiscountType(request.discountType());
        coupon.setDiscountValue(request.discountValue().setScale(2, RoundingMode.HALF_UP));
        coupon.setMinOrderAmount(request.minOrderAmount());
        coupon.setMaxUses(request.maxUses());
        coupon.setExpiresAt(request.expiresAt());
        coupon.setActive(request.active() == null || request.active());
    }

    private Coupon find(Long id) {
        return couponRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("Coupon", id));
    }
}
