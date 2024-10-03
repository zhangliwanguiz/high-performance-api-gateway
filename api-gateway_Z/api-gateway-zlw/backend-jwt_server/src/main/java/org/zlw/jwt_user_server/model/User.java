package org.zlw.jwt_user_server.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import javax.persistence.*;

@Table(indexes = {@Index(columnList = "phoneNumber", unique = true)})
@Entity
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class User {
    @Id
    @GeneratedValue
    private long id;

    private String nickname;

    private String phoneNumber;

    //......
}
