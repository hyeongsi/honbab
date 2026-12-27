package sihyeong.johbab.recruitment.application;

/** Replacement requires authenticated identities, access checks and durable idempotency. */
public interface RecruitmentSafetyGate { void requireReady(long memberId, String operation, String key); }
