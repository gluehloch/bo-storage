/*
 * ============================================================================
 * Project betoffice-storage Copyright (c) 2017-2026 by Andre Winkler. All rights
 * reserved.
 * ============================================================================
 * GNU GENERAL PUBLIC LICENSE TERMS AND CONDITIONS FOR COPYING, DISTRIBUTION AND
 * MODIFICATION
 * 
 * This program is free software; you can redistribute it and/or modify it under
 * the terms of the GNU General Public License as published by the Free Software
 * Foundation; either version 2 of the License, or (at your option) any later
 * version.
 * 
 * This program is distributed in the hope that it will be useful, but WITHOUT
 * ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS
 * FOR A PARTICULAR PURPOSE. See the GNU General Public License for more
 * details.
 * 
 * You should have received a copy of the GNU General Public License along with
 * this program; if not, write to the Free Software Foundation, Inc., 59 Temple
 * Place, Suite 330, Boston, MA 02111-1307 USA
 */

package de.betoffice.storage.season.entity;

import java.util.Collection;
import java.util.List;

import de.betoffice.storage.user.entity.UserEntity;
import de.betoffice.storage.user.entity.UserProfileDto;

/**
 * Map {@link User} to {@link SeasonMemberDto}.
 * 
 * @author Andre Winkler
 */
public class SeasonMemberDtoMapper {

    public static SeasonMemberDto map(UserProfileDto user, SeasonMemberDto seasonMemberJson) {
        seasonMemberJson.setNickname(user.getNickname());
        return seasonMemberJson;
    }

    public static SeasonMemberDto map(UserEntity user, SeasonMemberDto seasonMemberJson) {
        seasonMemberJson.setNickname(user.getNickname().value());
        return seasonMemberJson;
    }

    public static List<SeasonMemberDto> mapUserProfile(Collection<UserProfileDto> users) {
        return users.stream().map(SeasonMemberDtoMapper::map).toList();

    }

    public static List<SeasonMemberDto> mapUserEntity(Collection<UserEntity> users) {
        return users.stream().map(SeasonMemberDtoMapper::map).toList();
    }

    private static SeasonMemberDto map(UserProfileDto user) {
        return map(user, new SeasonMemberDto());
    }

    private static SeasonMemberDto map(UserEntity user) {
        return map(user, new SeasonMemberDto());
    }

}
