package com.snapbuy.modules.system.service;

import com.snapbuy.modules.resource.service.ImageStorageService;

import com.snapbuy.modules.auth.dto.AuthDtos;
import com.snapbuy.common.dto.Requests;
import java.util.Map;
import org.springframework.web.multipart.MultipartFile;

public interface ProfileService {
    AuthDtos.UserView profile();

    AuthDtos.UserView updateProfile(Requests.Profile input, Map<String, MultipartFile> files);

    ImageStorageService.ProfileImage profileImage(String id, String filename);
}
