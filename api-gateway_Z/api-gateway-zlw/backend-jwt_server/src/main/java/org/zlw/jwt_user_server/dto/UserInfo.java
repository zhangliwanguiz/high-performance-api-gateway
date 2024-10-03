package org.zlw.jwt_user_server.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class UserInfo {
    private long id;
    private String nickname;
    private String phoneNumber;
    //.......
}
