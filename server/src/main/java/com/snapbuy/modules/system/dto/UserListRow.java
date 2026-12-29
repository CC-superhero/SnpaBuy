package com.snapbuy.modules.system.dto;

import java.math.BigDecimal;

public record UserListRow(String id, String nickname, String phone, boolean banned, boolean deleted,
                          BigDecimal points, String inviteCode, String inviterId, String inviterNickname,
                          String role) { }
