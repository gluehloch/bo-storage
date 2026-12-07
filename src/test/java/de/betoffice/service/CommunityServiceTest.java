/*
 * ============================================================================
 * Project betoffice-storage Copyright (c) 2000-2026 by Andre Winkler. All
 * rights reserved.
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
 *
 */

package de.betoffice.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
import java.util.Set;

import javax.sql.DataSource;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.transaction.TestTransaction;

import de.betoffice.conf.BetofficeTestConfig;
import de.betoffice.database.data.DatabaseTestData.DataLoader;
import de.betoffice.service.request.CommunityCreateCommand;
import de.betoffice.service.request.UserCreateCommand;
import de.betoffice.storage.community.CommunityDto;
import de.betoffice.storage.community.CommunityFilter;
import de.betoffice.storage.community.entity.CommunityReference;
import de.betoffice.storage.season.SeasonType;
import de.betoffice.storage.season.entity.SeasonEntity;
import de.betoffice.storage.season.entity.SeasonReference;
import de.betoffice.storage.user.entity.Nickname;
import de.betoffice.storage.user.entity.UserEntity;
import de.betoffice.storage.user.entity.UserProfileDto;
import de.betoffice.validation.ServiceResult;

/**
 * Service test for the community manager.
 * 
 * @author Andre Winkler
 */
@BetofficeTestConfig
class CommunityServiceTest {

    @Autowired
    private DataSource dataSource;

    @Autowired
    private UserService userService;

    @Autowired
    private CommunityService communityService;

    @Autowired
    private SeasonManagerService seasonManagerService;

    private DatabaseSetUpAndTearDown dsuatd;

    @BeforeEach
    public void setUp() throws Exception {
        dsuatd = new DatabaseSetUpAndTearDown(dataSource);
        dsuatd.tearDown();
        dsuatd.setUp(DataLoader.EMPTY);
    }

    @AfterEach
    public void tearDown() throws SQLException {
        dsuatd.tearDown();
    }

    @Test
    void defaultPlayerGroup() {
        SeasonReference seasonReference = SeasonReference.of("2006", "WM Deutschland");
        assertThat(CommunityService.defaultPlayerGroup(seasonReference).getShortName()).isEqualTo("TDKB 2006");
    }

    @Test
    void createCommunity() {
        assertThat(TestTransaction.isActive()).isFalse();

        final SeasonEntity bundesliga = new SeasonEntity(SeasonReference.of("2020/2021", "Bundesliga"));
        bundesliga.setMode(SeasonType.LEAGUE);
        seasonManagerService.createSeason(bundesliga);

        final Nickname nickname = Nickname.of("Frosch");
        final UserCreateCommand createUserCommand = new UserCreateCommand(nickname.getNickname(), "Andre", "Winkler",
                "email@email.de", "Password", "1234567890");
        final ServiceResult<UserProfileDto> serviceResult = userService.create(createUserCommand);
        assertThat(serviceResult.isSuccessful()).isTrue();
        assertThat(serviceResult.orElseThrow().getSurname()).isEqualTo("Andre");
        assertThat(serviceResult.orElseThrow().getName()).isEqualTo("Winkler");

        final CommunityCreateCommand command = new CommunityCreateCommand(
                CommunityReference.of("TDKB"),
                bundesliga.getReference(),
                "TDKB_short",
                "2024",
                nickname);

        final ServiceResult<CommunityDto> serviceResult2 = communityService.create(command);
        assertThat(serviceResult2.isSuccessful()).isTrue();

        final CommunityDto community = serviceResult2.orElseThrow();
        assertThat(community.getCommunityManager().getNickname()).isEqualTo("Frosch");
        assertThat(community.getName()).isEqualTo("TDKB_short");
    }

    @Test
    void addAndRemoveCommunityMembers() {
        final SeasonEntity bundesliga = new SeasonEntity(SeasonReference.of("2020/2021", "Bundesliga"));
        bundesliga.setMode(SeasonType.LEAGUE);
        seasonManagerService.createSeason(bundesliga);

        final Nickname frosch = Nickname.of("Frosch");
        final UserEntity communityManager = new UserEntity();
        communityManager.setEmail("email@email.de");
        communityManager.setName("Winkler");
        communityManager.setSurname("Andre");
        communityManager.setNickname(frosch);
        communityManager.setPassword("Passwort");

        final UserCreateCommand userCreateCommand = new UserCreateCommand(
                communityManager.getNickname().getNickname(),
                communityManager.getSurname(),
                communityManager.getName(),
                communityManager.getEmail(),
                communityManager.getPassword(),
                "1234567890");
        final ServiceResult<UserProfileDto> serviceResultCreateUser = userService.create(userCreateCommand);
        assertThat(serviceResultCreateUser.isSuccessful()).isTrue();
        assertThat(serviceResultCreateUser.orElseThrow().getName()).isEqualTo(communityManager.getName());

        final CommunityCreateCommand command = new CommunityCreateCommand(
                CommunityReference.of("TDKB"),
                bundesliga.getReference(),
                "TDKB_short",
                "2024",
                frosch);
        final ServiceResult<CommunityDto> serviceResultCreateCommunity = communityService.create(command);
        assertThat(serviceResultCreateCommunity.isSuccessful()).isTrue();

        final CommunityDto community = serviceResultCreateCommunity.orElseThrow();
        assertThat(community.getCommunityManager().getNickname())
                .isEqualTo(communityManager.getNickname().getNickname());
        assertThat(community.getName()).isEqualTo("TDKB_short");

        final UserCreateCommand createUserACommand = new UserCreateCommand("DemoA", "DemoA-FirstName", "DemoA-LastName",
                "demoA@email.de", "DemoA-Password", "1234567890");
        final ServiceResult<UserProfileDto> serviceResult2 = userService.create(createUserACommand);

        final UserCreateCommand createuserBCommand = new UserCreateCommand("DemoB", "DemoB-FirstName", "DemoB-LastName",
                "demoB@email.de", "DemoB-Password", "1234567890");
        final ServiceResult<UserProfileDto> serviceResult3 = userService.create(createuserBCommand);

        communityService.addMember(community.toCommunityReference(),
                Nickname.of(serviceResult2.orElseThrow().getNickname()));
        communityService.addMember(community.toCommunityReference(),
                Nickname.of(serviceResult3.orElseThrow().getNickname()));

        final Set<UserProfileDto> members = communityService.findMembers(community.toCommunityReference());
        assertThat(members).hasSize(2);
    }

    @Test
    void filterCommunities() {
        SeasonReference bundesligaRef = SeasonReference.of("2020/2021", "Bundesliga");
        SeasonEntity bundesliga = new SeasonEntity(bundesligaRef);
        bundesliga.setMode(SeasonType.LEAGUE);
        seasonManagerService.createSeason(bundesliga);

        final Nickname nickname = Nickname.of("Frosch");
        final UserCreateCommand createUserCommand = new UserCreateCommand(nickname.getNickname(), "Andre", "Winkler",
                "email@email.de", "Password", "1234567890");
        final ServiceResult<UserProfileDto> serviceResult = userService.create(createUserCommand);
        assertThat(serviceResult.isSuccessful()).isTrue();

        communityService.create(new CommunityCreateCommand(
                CommunityReference.of("CM_A"), bundesligaRef, "CM_A_short", "2024", nickname));
        communityService.create(new CommunityCreateCommand(
                CommunityReference.of("CM_B"), bundesligaRef, "CM_B_short", "2024", nickname));
        communityService.create(new CommunityCreateCommand(
                CommunityReference.of("CM_C"), bundesligaRef, "CM_C_short", "2024", nickname));
        communityService.create(new CommunityCreateCommand(
                CommunityReference.of("CM_D"), bundesligaRef, "CM_D_short", "2024", nickname));
        communityService.create(new CommunityCreateCommand(
                CommunityReference.of("CM_E"), bundesligaRef, "CM_E_short", "2024", nickname));

        CommunityFilter communityFilter = new CommunityFilter();
        communityFilter.setShortName("CM");

        Page<CommunityDto> list = communityService.findCommunities(communityFilter, PageRequest.of(0, 10));
        assertThat(list).hasSize(5);

        communityService.create(
                new CommunityCreateCommand(CommunityReference.of("aw1"), bundesligaRef, "aw1_short", "2024", nickname));
        communityService.create(
                new CommunityCreateCommand(CommunityReference.of("aw2"), bundesligaRef, "aw2_short", "2024", nickname));
        communityService.create(
                new CommunityCreateCommand(CommunityReference.of("aw3"), bundesligaRef, "aw3_short", "2024", nickname));
        communityService.create(
                new CommunityCreateCommand(CommunityReference.of("aw4"), bundesligaRef, "aw4_short", "2024", nickname));

        assertThat(communityService.findCommunities(CommunityFilter.shortName("aw"), PageRequest.of(0, 10)))
                .hasSize(4);
        assertThat(communityService.findCommunities(CommunityFilter.shortName("aw1"), PageRequest.of(0, 10)))
                .hasSize(1);
    }

}
