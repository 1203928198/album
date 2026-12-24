package com.example.ht.service;

import org.springframework.http.ResponseEntity;

public interface ImageThumbnailService {
    ResponseEntity<?> serve(String requestUri);

    void preGenerate(String storedPathOrUrl, int width);

    String buildThumbnailUrl(String originalUrl, int width);
}
