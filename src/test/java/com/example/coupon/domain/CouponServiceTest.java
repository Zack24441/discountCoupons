package com.example.coupon.domain;

import com.example.coupon.domain.exception.CouponAlreadyRedeemedException;
import com.example.coupon.domain.exception.CouponExhaustedException;
import com.example.coupon.domain.exception.CouponNotFoundException;
import com.example.coupon.domain.exception.CountryNotAllowedException;
import com.example.coupon.domain.exception.DuplicateCouponCodeException;
import com.example.coupon.geo.GeoLocationService;
import com.example.coupon.geo.GeoProperties;
import com.example.coupon.repository.CouponRedemptionRepository;
import com.example.coupon.repository.CouponRepository;
import io.micronaut.data.exceptions.DataAccessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

import java.sql.SQLException;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.anyLong;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class CouponServiceTest {

    private CouponRepository couponRepository;
    private CouponRedemptionRepository redemptionRepository;
    private GeoLocationService geoLocationService;
    private GeoProperties geoProperties;
    private CouponService service;

    @BeforeEach
    void setUp() {
        couponRepository = mock(CouponRepository.class);
        redemptionRepository = mock(CouponRedemptionRepository.class);
        geoLocationService = mock(GeoLocationService.class);
        geoProperties = new GeoProperties(); // default: rejectWhenCountryUnknown = true
        service = new CouponService(couponRepository, redemptionRepository, geoLocationService, geoProperties);
    }

    // --- createCoupon ---

    @Test
    void createCoupon_normalisesCodeAndCountry_andStartsAtZeroUses() {
        when(couponRepository.existsByCode("WIOSNA")).thenReturn(false);
        when(couponRepository.save(any())).thenAnswer(inv -> withId((Coupon) inv.getArgument(0)));

        Coupon created = service.createCoupon("  wiosna ", "pl", 5);

        ArgumentCaptor<Coupon> captor = ArgumentCaptor.forClass(Coupon.class);
        verify(couponRepository).save(captor.capture());
        Coupon persisted = captor.getValue();
        assertEquals("WIOSNA", persisted.code());
        assertEquals("PL", persisted.country());
        assertEquals(0, persisted.currentUses());
        assertEquals(5, persisted.maxUses());
        assertEquals(1L, created.id());
    }

    @Test
    void createCoupon_rejectsDuplicateCode_caseInsensitively() {
        when(couponRepository.existsByCode("WIOSNA")).thenReturn(true);

        assertThrows(DuplicateCouponCodeException.class, () -> service.createCoupon("wiosna", "PL", 3));
        verify(couponRepository, never()).save(any());
    }

    @Test
    void createCoupon_translatesUniqueViolation_toDuplicate() {
        when(couponRepository.existsByCode("WIOSNA")).thenReturn(false);
        when(couponRepository.save(any())).thenThrow(uniqueViolation());

        assertThrows(DuplicateCouponCodeException.class, () -> service.createCoupon("WIOSNA", "PL", 3));
    }

    // --- redeem ---

    @Test
    void redeem_unknownCode_throwsNotFound_beforeTouchingGeo() {
        when(couponRepository.findByCode("WIOSNA")).thenReturn(Optional.empty());

        assertThrows(CouponNotFoundException.class, () -> service.redeem("wiosna", "user-1", "1.2.3.4"));
        verifyNoInteractions(geoLocationService);
    }

    @Test
    void redeem_countryMismatch_throws_andDoesNotConsumeUsage() {
        when(couponRepository.findByCode("WIOSNA")).thenReturn(Optional.of(coupon(1, "WIOSNA", "PL", 5, 0)));
        when(geoLocationService.resolveCountryCode("1.2.3.4")).thenReturn(Optional.of("US"));

        assertThrows(CountryNotAllowedException.class, () -> service.redeem("WIOSNA", "user-1", "1.2.3.4"));
        verify(redemptionRepository, never()).save(any());
        verify(couponRepository, never()).incrementUsageIfAvailable(anyLong());
    }

    @Test
    void redeem_countryUndetermined_isRejectedByDefault() {
        when(couponRepository.findByCode("WIOSNA")).thenReturn(Optional.of(coupon(1, "WIOSNA", "PL", 5, 0)));
        when(geoLocationService.resolveCountryCode("1.2.3.4")).thenReturn(Optional.empty());

        assertThrows(CountryNotAllowedException.class, () -> service.redeem("WIOSNA", "user-1", "1.2.3.4"));
    }

    @Test
    void redeem_countryUndetermined_isAllowed_whenConfiguredLenient() {
        geoProperties.setRejectWhenCountryUnknown(false);
        when(couponRepository.findByCode("WIOSNA")).thenReturn(Optional.of(coupon(1, "WIOSNA", "PL", 5, 0)));
        when(geoLocationService.resolveCountryCode("1.2.3.4")).thenReturn(Optional.empty());
        when(redemptionRepository.existsByCouponIdAndUserId(1L, "user-1")).thenReturn(false);
        when(redemptionRepository.save(any())).thenAnswer(inv -> withId((CouponRedemption) inv.getArgument(0)));
        when(couponRepository.incrementUsageIfAvailable(1L)).thenReturn(1L);
        when(couponRepository.findById(1L)).thenReturn(Optional.of(coupon(1, "WIOSNA", "PL", 5, 1)));

        RedemptionResult result = service.redeem("WIOSNA", "user-1", "1.2.3.4");

        assertEquals(1, result.coupon().currentUses());
    }

    @Test
    void redeem_alreadyRedeemedByUser_throws_andDoesNotConsumeUsage() {
        when(couponRepository.findByCode("WIOSNA")).thenReturn(Optional.of(coupon(1, "WIOSNA", "PL", 5, 0)));
        when(geoLocationService.resolveCountryCode("1.2.3.4")).thenReturn(Optional.of("PL"));
        when(redemptionRepository.existsByCouponIdAndUserId(1L, "user-1")).thenReturn(true);

        assertThrows(CouponAlreadyRedeemedException.class, () -> service.redeem("WIOSNA", "user-1", "1.2.3.4"));
        verify(redemptionRepository, never()).save(any());
        verify(couponRepository, never()).incrementUsageIfAvailable(anyLong());
    }

    @Test
    void redeem_uniqueViolationOnInsert_throwsAlreadyRedeemed_andDoesNotConsumeUsage() {
        when(couponRepository.findByCode("WIOSNA")).thenReturn(Optional.of(coupon(1, "WIOSNA", "PL", 5, 0)));
        when(geoLocationService.resolveCountryCode("1.2.3.4")).thenReturn(Optional.of("PL"));
        when(redemptionRepository.existsByCouponIdAndUserId(1L, "user-1")).thenReturn(false);
        when(redemptionRepository.save(any())).thenThrow(uniqueViolation());

        assertThrows(CouponAlreadyRedeemedException.class, () -> service.redeem("WIOSNA", "user-1", "1.2.3.4"));
        verify(couponRepository, never()).incrementUsageIfAvailable(anyLong());
    }

    @Test
    void redeem_whenExhausted_throwsExhausted() {
        when(couponRepository.findByCode("WIOSNA")).thenReturn(Optional.of(coupon(1, "WIOSNA", "PL", 2, 2)));
        when(geoLocationService.resolveCountryCode("1.2.3.4")).thenReturn(Optional.of("PL"));
        when(redemptionRepository.existsByCouponIdAndUserId(1L, "user-1")).thenReturn(false);
        when(redemptionRepository.save(any())).thenAnswer(inv -> withId((CouponRedemption) inv.getArgument(0)));
        when(couponRepository.incrementUsageIfAvailable(1L)).thenReturn(0L);

        assertThrows(CouponExhaustedException.class, () -> service.redeem("WIOSNA", "user-1", "1.2.3.4"));
    }

    @Test
    void redeem_success_savesRedemptionThenIncrements_andReturnsUpdatedCoupon() {
        when(couponRepository.findByCode("WIOSNA")).thenReturn(Optional.of(coupon(1, "WIOSNA", "PL", 5, 2)));
        when(geoLocationService.resolveCountryCode("1.2.3.4")).thenReturn(Optional.of("pl")); // lower-case from provider
        when(redemptionRepository.existsByCouponIdAndUserId(1L, "user-1")).thenReturn(false);
        when(redemptionRepository.save(any())).thenAnswer(inv -> withId((CouponRedemption) inv.getArgument(0)));
        when(couponRepository.incrementUsageIfAvailable(1L)).thenReturn(1L);
        when(couponRepository.findById(1L)).thenReturn(Optional.of(coupon(1, "WIOSNA", "PL", 5, 3)));

        RedemptionResult result = service.redeem("wiosna", "user-1", "1.2.3.4");

        assertEquals(3, result.coupon().currentUses());
        assertEquals("user-1", result.redemption().userId());

        InOrder inOrder = inOrder(redemptionRepository, couponRepository);
        inOrder.verify(redemptionRepository).save(any());
        inOrder.verify(couponRepository).incrementUsageIfAvailable(1L);
    }

    // --- getCoupon ---

    @Test
    void getCoupon_returnsCoupon_caseInsensitively() {
        when(couponRepository.findByCode("WIOSNA")).thenReturn(Optional.of(coupon(1, "WIOSNA", "PL", 5, 2)));

        Coupon found = service.getCoupon("wiosna");

        assertEquals(1L, found.id());
        assertEquals(2, found.currentUses());
    }

    @Test
    void getCoupon_unknownCode_throwsNotFound() {
        when(couponRepository.findByCode("WIOSNA")).thenReturn(Optional.empty());

        assertThrows(CouponNotFoundException.class, () -> service.getCoupon("wiosna"));
    }

    // --- helpers ---

    private static Coupon coupon(long id, String code, String country, int max, int current) {
        return new Coupon(id, code, country, max, current, Instant.parse("2026-01-01T00:00:00Z"));
    }

    private static Coupon withId(Coupon c) {
        return new Coupon(1L, c.code(), c.country(), c.maxUses(), c.currentUses(), Instant.now());
    }

    private static CouponRedemption withId(CouponRedemption r) {
        return new CouponRedemption(99L, r.couponId(), r.userId(), Instant.now());
    }

    private static DataAccessException uniqueViolation() {
        return new DataAccessException("duplicate key value violates unique constraint",
                new SQLException("duplicate key value violates unique constraint", "23505"));
    }
}
