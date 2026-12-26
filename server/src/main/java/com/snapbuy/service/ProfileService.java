package com.snapbuy.service;

import com.snapbuy.dto.AuthDtos;
import com.snapbuy.dto.Requests;
import java.util.Map;
import org.springframework.web.multipart.MultipartFile;

public interface ProfileService {
    AuthDtos.UserView profile();

    AuthDtos.UserView updateProfile(Requests.Profile input, Map<String, MultipartFile> files);

    ImageStorageService.ProfileImage profileImage(Long id, String filename);
}
