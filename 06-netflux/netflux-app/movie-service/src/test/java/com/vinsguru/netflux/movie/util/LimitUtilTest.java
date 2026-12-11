package com.vinsguru.netflux.movie.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LimitUtilTest {

    @Test
    @DisplayName("Should return the default limit of 20 when limit is null")
    void shouldReturnDefaultWhenNull() {
        assertThat(LimitUtil.clamp(null)).isEqualTo(20);
    }

    @Test
    @DisplayName("Should clamp a limit below 1 to 1 using the default max of 100")
    void shouldClampBelowMinimumUsingDefaultMax() {
        assertThat(LimitUtil.clamp(0)).isEqualTo(1);
        assertThat(LimitUtil.clamp(-10)).isEqualTo(1);
    }

    @Test
    @DisplayName("Should clamp a limit above 100 to 100 using the default max")
    void shouldClampAboveMaximumUsingDefaultMax() {
        assertThat(LimitUtil.clamp(500)).isEqualTo(100);
    }

    @Test
    @DisplayName("Should return the given limit unchanged when within bounds using the default max")
    void shouldReturnGivenLimitWhenWithinDefaultBounds() {
        assertThat(LimitUtil.clamp(50)).isEqualTo(50);
    }

    @Test
    @DisplayName("Should return the default limit of 20 when limit is null, regardless of custom max")
    void shouldReturnDefaultWhenNullWithCustomMax() {
        assertThat(LimitUtil.clamp(null, 20)).isEqualTo(20);
    }

    @Test
    @DisplayName("Should clamp a limit below 1 to 1 using a custom max")
    void shouldClampBelowMinimumUsingCustomMax() {
        assertThat(LimitUtil.clamp(0, 20)).isEqualTo(1);
        assertThat(LimitUtil.clamp(-5, 20)).isEqualTo(1);
    }

    @Test
    @DisplayName("Should clamp a limit above a custom max down to that max")
    void shouldClampAboveCustomMaximum() {
        assertThat(LimitUtil.clamp(50, 20)).isEqualTo(20);
    }

    @Test
    @DisplayName("Should return the given limit unchanged when within custom bounds")
    void shouldReturnGivenLimitWhenWithinCustomBounds() {
        assertThat(LimitUtil.clamp(10, 20)).isEqualTo(10);
    }

    @Test
    @DisplayName("Should accept a limit exactly at the custom max boundary")
    void shouldAcceptLimitAtCustomMaxBoundary() {
        assertThat(LimitUtil.clamp(20, 20)).isEqualTo(20);
    }

}
