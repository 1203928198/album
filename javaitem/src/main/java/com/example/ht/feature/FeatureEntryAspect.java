package com.example.ht.feature;

import lombok.RequiredArgsConstructor;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.stereotype.Component;

@Aspect
@Component
@RequiredArgsConstructor
public class FeatureEntryAspect {
    private final FeatureEntryService service;
    @Before("@annotation(required)")
    public void check(FeatureEntryRequired required) { service.requireEnabled(required.value()); }
}
