package com.bart.maris.middleware.domain.consist;

/** a question box a consist screen asks; the caller answers by sending {@code answers: {name: true|false}} */
public record Question(String name, String text) {}
