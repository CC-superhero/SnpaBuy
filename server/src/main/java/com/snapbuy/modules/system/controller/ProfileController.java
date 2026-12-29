package com.snapbuy.modules.system.controller;

import com.snapbuy.modules.auth.dto.AuthDtos;
import com.snapbuy.common.dto.Requests;
import com.snapbuy.modules.system.service.ProfileService;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api")
public class ProfileController {
    private final ProfileService service;

    public ProfileController(ProfileService service) {
        this.service = service;
    }

    @PostMapping("/user/profile")
    public AuthDtos.UserView profile() {
        return service.profile();
    }

    @PostMapping(value = "/user/profile/update", consumes = "application/json")
    public AuthDtos.UserView updateProfile(@RequestBody Requests.Profile body) {
        return service.updateProfile(body, Map.of());
    }

    @PostMapping(value = "/user/profile/update", consumes = "multipart/form-data")
    public AuthDtos.UserView updateProfile(@RequestPart("profile") Requests.Profile body,
                                           @RequestParam Map<String, MultipartFile> files) {
        return service.updateProfile(body, files);
    }

    @PostMapping("/user/profile/images")
    public ResponseEntity<ByteArrayResource> profileImage(@Valid @RequestBody Requests.ProfileImage body) {
        var image = service.profileImage(body.id(), body.filename());
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(image.contentType()))
                .cacheControl(CacheControl.noStore()).header("X-Content-Type-Options", "nosniff")
                .body(new ByteArrayResource(image.bytes()));
    }
}
