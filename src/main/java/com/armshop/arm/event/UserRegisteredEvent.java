package com.armshop.arm.event;

public record UserRegisteredEvent(Long userId, String email, String fullName) {
}
