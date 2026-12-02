package com.campusoverflow.reputation.api;

import java.math.BigInteger;

public record MismatchView(long userId, BigInteger accountReputation, BigInteger ledgerSum) {
}
