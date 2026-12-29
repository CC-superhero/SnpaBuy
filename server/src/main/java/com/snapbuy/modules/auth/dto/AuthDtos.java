package com.snapbuy.modules.auth.dto;

import jakarta.validation.constraints.NotBlank;
import com.snapbuy.modules.system.entity.UserAccount;

public final class AuthDtos {
    private AuthDtos() { }
    public record CodeRequest(@NotBlank String phone) { }
    public record RegisterRequest(@NotBlank String phone, @NotBlank String verificationCode,
                                  @NotBlank String password, @NotBlank String nickname,
                                  @NotBlank String inviteCode, String fullName, String address,
                                  String bankCard, String wechatCode, String alipayCode,
                                  String avatarUrl, String idCard) { }
    public record LoginRequest(@NotBlank String phone, @NotBlank String password) { }
    public record Access(String home, boolean userAccess, boolean adminAccess, String revision,
                         java.util.List<String> roles, java.util.List<String> permissions, java.util.List<String> routes,
                         java.util.Map<String,String> titles, java.util.Map<String,String> groups, java.util.Map<String,String> icons,
                         java.util.List<String> pagePaths) {
        public boolean backend() { return adminAccess; }
    }
    public record Context(UserView user, Access access) {}
    public record Refresh(@NotBlank String refreshToken) {}
    public record Revoke(@jakarta.validation.constraints.NotNull @com.snapbuy.common.RecordId String userId, @NotBlank String reason) {}
    public record AuthResult(String token, UserView user, String refreshToken, long accessExpiresAt,
                             long refreshExpiresAt, Access access) { }
    public record UserView(String id, String phone, String nickname, String inviteCode, String inviterId,
                           String role, boolean banned, boolean deleted, java.math.BigDecimal points,
                           String fullName, String address, String bankCard, String wechatCode,
                           String alipayCode, String avatarUrl, String idCard) {
        public static UserView from(UserAccount user) {
            return new UserView(user.getId(), user.getPhone(), user.getNickname(), user.getInviteCode(), user.getInviterId(),
                    user.getRole(), user.isBanned(), user.isDeleted(), user.getPoints(), user.getFullName(), user.getAddress(), user.getBankCard(),
                    user.getWechatCode(), user.getAlipayCode(), user.getAvatarUrl(), user.getIdCard());
        }
    }
}
