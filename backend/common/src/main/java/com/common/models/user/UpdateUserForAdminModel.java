package com.common.models.user;

import lombok.Data;
import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;

import com.common.enums.Gender;
import com.common.enums.UserRole;
import com.common.enums.UserStatus;
import com.common.validation.AllowedUserEmailDomain;
import com.common.validation.ValidVietnamMobilePhone;

import jakarta.validation.constraints.*;

import java.time.LocalDate;
import com.fasterxml.jackson.annotation.JsonFormat;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class UpdateUserForAdminModel {
    @NotBlank(message = "validate.user.username.required")
    @Size(min = 3, max = 50, message = "validate.user.username.size")
    private String username;

    @NotBlank(message = "validate.user.fullname.required")
    @Size(max = 100, message = "validate.user.fullname.size")
    private String fullname;
    
    @NotBlank(message = "validate.user.email.required")
    @Email(message = "validate.user.email.invalidFormat")
    @AllowedUserEmailDomain
    private String email;
    
    @NotBlank(message = "validate.user.phone.required")
    @ValidVietnamMobilePhone
    private String phone;
    
    @NotNull(message = "validate.user.gender.required")
    private Gender gender;
    
    @NotNull(message = "validate.user.birth.required")
    @PastOrPresent(message = "validate.user.birth.invalidFormat")
    @JsonFormat(pattern = "dd-MM-yyyy")
    private LocalDate birth;
    
    @NotBlank(message = "validate.user.address.required")
    @Size(max = 255, message = "validate.user.address.size")
    private String address;
    
    @NotNull(message = "validate.user.role.required")
    private UserRole role;
    
    @NotNull(message = "validate.user.userStatus.required")
    private UserStatus userStatus;

    /** Đổi mật khẩu: gửi chuỗi ≥ 6 ký tự; bỏ qua hoặc null = giữ mật khẩu cũ. */
    @Size(min = 6, max = 100, message = "validate.user.password.size")
    private String password;
}
