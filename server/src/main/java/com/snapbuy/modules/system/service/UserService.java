package com.snapbuy.modules.system.service;

import com.snapbuy.core.Codes.*;

import com.snapbuy.modules.auth.dto.AuthDtos;
import com.snapbuy.common.dto.Requests;
import com.snapbuy.modules.system.dto.UserListRow;
import java.util.List;
import java.util.Map;
import org.springframework.web.multipart.MultipartFile;

public interface UserService {
    List<UserListRow> users(String inviterId, String keyword, String nickname, String phone, AccountState status);

    AuthDtos.UserView user(String id);

    AuthDtos.UserView editUser(String id, Requests.UserEdit input, Map<String, MultipartFile> files);

    AuthDtos.UserView setBanned(String id, boolean banned);

    void deleteUser(String id);
}
