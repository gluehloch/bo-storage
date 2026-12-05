package de.betoffice.storage.user.entity;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record UserChangeTokenDto(Nickname nickname, String changeToken) {

}
