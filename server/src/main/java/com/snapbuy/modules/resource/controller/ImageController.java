package com.snapbuy.modules.resource.controller;

import com.snapbuy.modules.resource.service.ImageStorageService;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import com.snapbuy.common.dto.Requests;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ImageController {
    private final ImageStorageService images;
    public ImageController(ImageStorageService images) { this.images = images; }

    @PostMapping("/api/images")
    public ResponseEntity<Resource> image(@Valid @RequestBody Requests.Image body) {
        var image = images.get(body.filename());
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.contentType()))
                .contentLength(image.length())
                .cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff")
                .body(new FileSystemResource(image.path()));
    }

    @PostMapping("/api/images/original")
    public ResponseEntity<Resource> original(@Valid @RequestBody Requests.Image body) {
        var image = images.getOriginal(body.filename());
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.contentType()))
                .contentLength(image.length())
                .cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff")
                .body(new FileSystemResource(image.path()));
    }
}
