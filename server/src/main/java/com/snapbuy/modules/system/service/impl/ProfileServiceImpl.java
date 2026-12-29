package com.snapbuy.modules.system.service.impl;

import com.snapbuy.common.BusinessException;
import com.snapbuy.modules.auth.dto.AuthDtos;
import com.snapbuy.common.dto.Requests;
import com.snapbuy.modules.system.entity.UserAccount;
import com.snapbuy.modules.system.mapper.UserAccountRepository;
import com.snapbuy.modules.auth.service.CurrentUserService;
import com.snapbuy.modules.resource.service.ImageStorageService;
import com.snapbuy.modules.system.service.ProfileService;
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
    public ImageStorageService.ProfileImage profileImage(String id, String filename) {
        UserAccount viewer = current.current();
        if (viewer.getId().equals(id)) return images.profileImage(viewer, filename);
        current.requireAdmin();
        if (!com.snapbuy.core.secure.utils.SecureUtil.permitted("user:sensitive"))
            throw new BusinessException("无权查看资料图片", org.springframework.http.HttpStatus.FORBIDDEN);
        return images.profileImage(users.findById(id).orElseThrow(() -> new BusinessException("用户不存在")), filename);
    }
}
