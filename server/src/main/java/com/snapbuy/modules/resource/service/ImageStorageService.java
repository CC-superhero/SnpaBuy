package com.snapbuy.modules.resource.service;

import com.snapbuy.common.dto.Views;
import com.snapbuy.modules.system.entity.UserAccount;
import java.nio.file.Path;
import java.util.Map;
import org.springframework.web.multipart.MultipartFile;

public interface ImageStorageService {
    record ProfileImage(byte[] bytes, String contentType) { }

    record ImageFile(Path path, String contentType, long length) { }

    Views.UploadedImageView save(MultipartFile file);

    ImageFile get(String filename);

    ImageFile getOriginal(String filename);

    void updateProfile(UserAccount user, Map<String, MultipartFile> files, String avatar, String wechat, String alipay);

    ProfileImage profileImage(UserAccount owner, String filename);
}
