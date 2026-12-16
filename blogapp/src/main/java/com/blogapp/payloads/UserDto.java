package com.blogapp.payloads;

import com.blogapp.models.Role;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.util.Set;

@NoArgsConstructor
@Getter
@Setter
public class UserDto {
    private int id;

    private String name;
    private String email;
    private String about;

    private Set<Role> roles;
    private Set<Integer> categoryIds;
}
