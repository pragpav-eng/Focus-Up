package com.dailyflow.domain.model

/** Thrown (and wrapped in [Result]) when user input violates a business rule. */
class DomainValidationException(message: String) : IllegalArgumentException(message)
