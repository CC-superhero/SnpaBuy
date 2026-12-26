package com.snapbuy.service.impl;

import com.snapbuy.common.BusinessException;
import com.snapbuy.dto.AuthDtos;
import com.snapbuy.dto.Requests;
import com.snapbuy.entity.UserAccount;
import com.snapbuy.repository.UserAccountRepository;
import com.snapbuy.service.CurrentUserService;
import com.snapbuy.service.ImageStorageService;
import com.snapbuy.service.ProfileService;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ProfileServiceImpl implements ProfileService {
    private final CurrentUserService current;
    private final UserAccountRepository users;
    private final ImageStorageService images;

    public ProfileServiceImpl(CurrentUserService current, UserAccountRepository users,
                              ImageStorageService images) {
        this.current = current;
        this.users = users;
        this.images = images;
    }

    @Override
    public AuthDtos.UserView profile() { return AuthDtos.UserView.from(current.current()); }

    @Override
    @Transactional
    public AuthDtos.UserView updateProfile(Requests.Profile input, Map<String, MultipartFile> files) {
        UserAccount user = users.lockById(current.current().getId()).orElseThrow();
        if (input.nickname() == null || input.nickname().isBlank() || !input.nickname().matches("[\\p{IsHan}]+"))
            throw new BusinessException("昵称必须包含汉字");
        user.setNickname(input.nickname()); user.setFullName(input.fullName()); user.setAddress(input.address());
        user.setBankCard(input.bankCard()); user.setIdCard(input.idCard());
        images.updateProfile(user, files, input.avatarUrl(), input.wechatCode(), input.alipayCode());
        users.updateById(user);
        return AuthDtos.UserView.from(user);
    }

    @Override
    public ImageStorageService.ProfileImage profileImage(Long id, String filename) {
        UserAccount viewer = current.current();
        if (viewer.getId().equals(id)) return images.profileImage(viewer, filename);
        current.requireAdmin();
        return images.profileImage(users.findById(id).orElseThrow(() -> new BusinessException("用户不存在")), filename);
    }
}
