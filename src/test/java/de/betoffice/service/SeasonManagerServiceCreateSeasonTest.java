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

import static org.junit.jupiter.api.Assertions.fail;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import javax.sql.DataSource;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import de.betoffice.database.data.DatabaseTestData.DataLoader;
import de.betoffice.service.request.CommunityCreateCommand;
import de.betoffice.service.request.UserCreateCommand;
import de.betoffice.storage.community.entity.CommunityReference;
import de.betoffice.storage.group.entity.GroupTypeEntity;
import de.betoffice.storage.season.SeasonType;
import de.betoffice.storage.season.entity.GameEntity;
import de.betoffice.storage.season.entity.GameListEntity;
import de.betoffice.storage.season.entity.GameResult;
import de.betoffice.storage.season.entity.GroupEntity;
import de.betoffice.storage.season.entity.SeasonEntity;
import de.betoffice.storage.season.entity.SeasonReference;
import de.betoffice.storage.team.entity.TeamEntity;
import de.betoffice.storage.tip.TippStatusType;
import de.betoffice.storage.user.UserResult;
import de.betoffice.storage.user.entity.Nickname;
import de.betoffice.storage.user.entity.UserEntity;
import de.betoffice.storage.user.entity.UserProfileDto;
import de.betoffice.validation.ServiceResult;
import de.betoffice.validation.ValidationException;

/**
 * Creates a season and test some service methods of class {@link DefaultSeasonManagerService}.
 *
 * @author Andre Winkler
 */
class SeasonManagerServiceCreateSeasonTest extends AbstractServiceTest {

    private static final String JUNIT_TOKEN = "#JUNIT#";

    private static final ZonedDateTime DATE_15_09_2010 = ZonedDateTime
            .of(LocalDateTime.of(LocalDate.of(2010, 9, 15), LocalTime.of(0, 0)), ZoneId.of("Europe/Berlin"));
    private static final ZonedDateTime DATE_08_09_2010 = ZonedDateTime
            .of(LocalDateTime.of(LocalDate.of(2010, 9, 8), LocalTime.of(0, 0)), ZoneId.of("Europe/Berlin"));
    private static final ZonedDateTime DATE_01_09_2010 = ZonedDateTime
            .of(LocalDateTime.of(LocalDate.of(2010, 9, 9), LocalTime.of(0, 0)), ZoneId.of("Europe/Berlin"));

    private static final CommunityReference communityReference = CommunityReference.of("Bundesliga 2010/11");

    private static final SeasonReference seasonReference = SeasonReference.of("2010/2011", "Bundesliga");

    private static final Nickname frosch = Nickname.of("Frosch");
    private static final Nickname peter = Nickname.of("Peter");
    private static final Nickname mrTipp = Nickname.of("mrTipp");
    private static final Set<Nickname> nicknames = Set.of(frosch, peter, mrTipp);

    @Autowired
    private DataSource dataSource;

    @Autowired
    private UserService userService;

    @Autowired
    private CommunityService communityService;

    @Autowired
    private SeasonManagerService seasonManagerService;

    @Autowired
    private TippService tippService;

    @Autowired
    private CommunityCalculatorService communityCalculatorService;

    @Autowired
    private MasterDataManagerService masterDataManagerService;

    private DatabaseSetUpAndTearDown dsuatd;

    @BeforeEach
    public void setUp() throws Exception {
        dsuatd = new DatabaseSetUpAndTearDown(dataSource);
        dsuatd.setUp(DataLoader.EMPTY);
    }

    @AfterEach
    public void tearDown() throws SQLException {
        dsuatd.tearDown();
    }

    private TeamEntity rwe;
    private TeamEntity schalke;
    private TeamEntity burghausen;
    private TeamEntity hsv;

    private GroupTypeEntity bundesliga_1;
    private GroupTypeEntity bundesliga_2;

    private SeasonEntity buli_2010;
    private GroupEntity buli_1_group;
    @SuppressWarnings("unused")
    private GroupEntity buli_2_group;

    //    private GameList round_01;
    //    private GameList round_02;
    //    private GameList round_03;

    // ------------------------------------------------------------------------

    @Test
    void testCreateSeasonAndAddTeams() {
        createTeams();
        createGroupTypes();
        createSeason();
        createGroups();
        addTeamsToBuli1();
    }

    @Test
    void testCreateSeasonAndAddRemoveTeams() {
        createTeams();
        createGroupTypes();
        createSeason();
        createGroups();
        addTeamsToBuli1();
        createUsers();
        createCommunity();

        List<TeamEntity> removeTeams = Arrays.asList(rwe, schalke);
        seasonManagerService.removeTeams(buli_2010, bundesliga_1, removeTeams);

        List<TeamEntity> teams = seasonManagerService.findTeams(buli_2010, bundesliga_1);
        assertThat(teams).hasSize(2);
        assertThat(teams.get(0)).isEqualTo(hsv);
        assertThat(teams.get(1)).isEqualTo(burghausen);
    }

    @Test
    void testCreateAndDeleteSeason() {
        createTeams();
        createGroupTypes();
        createSeason();
        createUsers();
        createGroups();
        addTeamsToBuli1();
        createRounds();

        try {
            seasonManagerService.deleteSeason(buli_2010);
            fail("Expected a BetofficeValidationException.");
        } catch (ValidationException ex) {
            assertThat(ex.getMessages()).hasSize(2)
                    .extracting("message")
                    .contains(
                            "Die Meisterschaft kann nicht entfernt werden, da Spieltage zu der Meisterschaft existieren.",
                            "Die Meisterschaft kann nicht entfernt werden, da Gruppen der Meisterschaft zugeordnet sind.");
        }
    }

    @Test
    void testCreateSeasonAndAddAllTeams() {
        createTeams();
        createGroupTypes();
        createSeason();
        createGroups();

        List<TeamEntity> teams = new ArrayList<>();
        teams.add(hsv);
        teams.add(schalke);
        teams.add(burghausen);
        teams.add(rwe);
        buli_1_group = seasonManagerService.addTeams(buli_2010, bundesliga_1, teams);
        assertThat(buli_1_group.getTeams()).hasSize(4);
    }

    @Test
    @Disabled("TODO: Test is ignored because it is not working yet. Transactional boundary is broken.")
    void testCreateSeasonAddRoundsAndDeleteRound() {
        createTeams();
        createGroupTypes();
        createSeason();
        createGroups();
        addTeamsToBuli1();
        createRounds();

        List<GameListEntity> rounds = seasonManagerService.findRounds(buli_2010);
        assertThat(rounds).hasSize(3);

        seasonManagerService.removeRound(buli_2010, rounds.get(0));

        List<GameListEntity> roundsAfterDelete = seasonManagerService.findRounds(buli_2010);
        assertThat(roundsAfterDelete).hasSize(2);
    }

    @Test
    void testCreateSeasonAndAddUsersTwice() {
        createTeams();
        createGroupTypes();
        createSeason();

        createUser(frosch, "Andre", "Winkler");
        createUser(peter, "Peter", "Groth");
        createUser(mrTipp, "Markus", "Rohloff");
        createCommunity();

        communityService.removeMember(communityReference, frosch);
        communityService.removeMember(communityReference, peter);
        communityService.removeMember(communityReference, mrTipp);

        communityService.addMember(communityReference, frosch);
        communityService.addMember(communityReference, peter);

        Set<UserEntity> members = communityService.findMembers(communityReference);
        assertThat(members).hasSize(2).extracting(UserEntity::getNickname).contains(frosch, peter);
    }

    @Test
    void testCreateMatches() {
        createTeams();
        createGroupTypes();
        SeasonEntity season = createSeason();
        createGroups();
        addTeamsToBuli1();
        createRounds();
        createMatches();

        List<GameListEntity> rounds = seasonManagerService.findRounds(season);
        assertThat(rounds).hasSize(3);

        GameListEntity round1 = seasonManagerService.findRound(season, 0).orElseThrow();
        assertThat(round1.size()).isEqualTo(2);

        GameListEntity round2 = seasonManagerService.findRound(season, 1).orElseThrow();
        assertThat(round2.size()).isEqualTo(2);

        GameListEntity round3 = seasonManagerService.findRound(season, 2).orElseThrow();
        assertThat(round3.size()).isEqualTo(2);
    }

    @Test
    public void testCreateMatchTipp() {
        createTeams();
        createGroupTypes();
        createSeason();
        createGroups();
        addTeamsToBuli1();
        createRounds();
        createMatches();
        createUsers();
        createCommunity();

        //        DATE_01_09_2010, rwe, schalke, 2, 0
        //        DATE_01_09_2010, hsv, burghausen, 1, 1
        //
        //        DATE_08_09_2010, burghausen, rwe, 1, 1
        //        DATE_08_09_2010, schalke, hsv, 1, 1
        //
        //        DATE_15_09_2010, rwe, hsv, 1, 2
        //        DATE_15_09_2010, burghausen, schalke, 0, 1        

        //
        // Frosch 2:0 | 1:1 || 1:1 | 1:1 || 1:2 | 0:1
        //

        UserProfileDto userFrosch = userService.findUser(frosch).orElseThrow();
        UserProfileDto userPeter = userService.findUser(peter).orElseThrow();
        UserProfileDto userMrTipp = userService.findUser(mrTipp).orElseThrow();

        GameListEntity round_01 = seasonManagerService.findRound(buli_2010, 0).orElseThrow();
        GameListEntity round_02 = seasonManagerService.findRound(buli_2010, 1).orElseThrow();
        GameListEntity round_03 = seasonManagerService.findRound(buli_2010, 2).orElseThrow();

        tippService.createOrUpdateTipp(JUNIT_TOKEN, round_01, userFrosch.toNickname(),
                List.of(new GameResult(2, 0), new GameResult(1, 1)), TippStatusType.USER);

        tippService.createOrUpdateTipp(JUNIT_TOKEN, round_02, userFrosch.toNickname(),
                List.of(new GameResult(1, 1), new GameResult(1, 1)), TippStatusType.USER);

        tippService.createOrUpdateTipp(JUNIT_TOKEN, round_03, userFrosch.toNickname(),
                List.of(new GameResult(1, 2), new GameResult(0, 1)), TippStatusType.USER);

        //
        // Peter
        //
        tippService.createOrUpdateTipp(JUNIT_TOKEN, round_01, userPeter.toNickname(),
                List.of(new GameResult(1, 1), new GameResult(1, 1)), TippStatusType.USER);

        tippService.createOrUpdateTipp(JUNIT_TOKEN, round_02, userPeter.toNickname(),
                List.of(new GameResult(2, 1), new GameResult(2, 1)), TippStatusType.USER);

        tippService.createOrUpdateTipp(JUNIT_TOKEN, round_03, userPeter.toNickname(),
                List.of(new GameResult(1, 2), new GameResult(0, 1)), TippStatusType.USER);

        //
        // mrTipp
        //
        tippService.createOrUpdateTipp(JUNIT_TOKEN, round_01, userMrTipp.toNickname(),
                List.of(new GameResult(2, 1), new GameResult(0, 0)), TippStatusType.USER);

        tippService.createOrUpdateTipp(JUNIT_TOKEN, round_02, userMrTipp.toNickname(),
                List.of(new GameResult(2, 2), new GameResult(2, 2)), TippStatusType.USER);

        tippService.createOrUpdateTipp(JUNIT_TOKEN, round_03, userMrTipp.toNickname(),
                List.of(new GameResult(1, 3), new GameResult(0, 2)), TippStatusType.USER);

        //
        // Calculate user ranking
        //
        List<UserResult> userResult = communityCalculatorService.calculateRanking(communityReference);
        assertThat(userResult.get(0).getNickname().getNickname()).isEqualTo(frosch.getNickname());
        assertThat(userResult.get(0).getTabPos()).isEqualTo(1);
        assertThat(userResult.get(0).getUserWin()).isEqualTo(6);
        assertThat(userResult.get(0).getUserTotoWin()).isEqualTo(0);
        assertThat(userResult.get(0).getTicket()).isEqualTo(0);

        assertThat(userResult.get(1).getNickname().getNickname()).isEqualTo(mrTipp.getNickname());
        assertThat(userResult.get(1).getTabPos()).isEqualTo(2);
        assertThat(userResult.get(1).getUserWin()).isEqualTo(0);
        assertThat(userResult.get(1).getUserTotoWin()).isEqualTo(6);
        assertThat(userResult.get(1).getTicket()).isEqualTo(0);

        assertThat(userResult.get(2).getNickname().getNickname()).isEqualTo(peter.getNickname());
        assertThat(userResult.get(2).getTabPos()).isEqualTo(3);
        assertThat(userResult.get(2).getUserWin()).isEqualTo(3);
        assertThat(userResult.get(2).getUserTotoWin()).isEqualTo(0);
        assertThat(userResult.get(2).getTicket()).isEqualTo(3);
    }

    private void createMatches() {
        createMatch(0, DATE_01_09_2010, rwe, schalke, 2, 0);
        createMatch(0, DATE_01_09_2010, hsv, burghausen, 1, 1);

        createMatch(1, DATE_08_09_2010, burghausen, rwe, 1, 1);
        createMatch(1, DATE_08_09_2010, schalke, hsv, 1, 1);

        createMatch(2, DATE_15_09_2010, rwe, hsv, 1, 2);
        createMatch(2, DATE_15_09_2010, burghausen, schalke, 0, 1);
    }

    private void createMatch(final int roundIndex, final ZonedDateTime date,
            final TeamEntity homeTeam, final TeamEntity guestTeam, final int homeGoals,
            final int guestGoals) {

        seasonManagerService.addMatch(buli_2010, roundIndex, date, bundesliga_1,
                homeTeam, guestTeam, homeGoals, guestGoals);

        GameListEntity round = seasonManagerService.findRound(buli_2010, roundIndex).orElseThrow();
        GameEntity match = seasonManagerService.findMatch(round, homeTeam, guestTeam).orElseThrow();

        assertThat(match.getHomeTeam()).isEqualTo(homeTeam);
        assertThat(match.getGuestTeam()).isEqualTo(guestTeam);
        assertThat(match.getResult().getHomeGoals()).isEqualTo(homeGoals);
        assertThat(match.getResult().getGuestGoals()).isEqualTo(guestGoals);
    }

    private void createRounds() {
        /* GameList round_01 = */ createRound(1, DATE_01_09_2010);
        /* GameList round_02 = */ createRound(2, DATE_08_09_2010);
        /* GameList round_03 = */ createRound(3, DATE_15_09_2010);

        assertThat(seasonManagerService.findRounds(buli_2010)).hasSize(3);

        assertThat(seasonManagerService.findRound(buli_2010, 0).orElseThrow()
                .getDateTime()).isEqualTo(DATE_01_09_2010);
        assertThat(seasonManagerService.findRound(buli_2010, 1).orElseThrow()
                .getDateTime()).isEqualTo(DATE_08_09_2010);
        assertThat(seasonManagerService.findRound(buli_2010, 2).orElseThrow()
                .getDateTime()).isEqualTo(DATE_15_09_2010);
    }

    private void addTeamsToBuli1() {
        GroupEntity group = seasonManagerService.addTeam(buli_2010, bundesliga_1, hsv);
        group = seasonManagerService.addTeam(buli_2010, bundesliga_1, schalke);
        group = seasonManagerService.addTeam(buli_2010, bundesliga_1, burghausen);
        group = seasonManagerService.addTeam(buli_2010, bundesliga_1, rwe);
        assertThat(group.getTeams()).hasSize(4);
        List<GroupEntity> groups = seasonManagerService.findGroups(buli_2010);
        assertThat(groups.get(0).getTeams()).hasSize(4);
    }

    private GameListEntity createRound(final int roundNr, final ZonedDateTime date) {
        GameListEntity round = seasonManagerService.addRound(buli_2010, date, bundesliga_1);
        assertThat(round.getSeason().size()).isEqualTo(roundNr);
        List<GameListEntity> rounds = seasonManagerService.findRounds(buli_2010);
        assertThat(rounds).hasSize(roundNr);
        assertThat(rounds.get(roundNr - 1).getDateTime()).isEqualTo(date);
        return round;
    }

    private void createGroups() {
        buli_2010 = seasonManagerService.addGroupType(buli_2010, bundesliga_1);
        buli_1_group = buli_2010.getGroup(bundesliga_1);
        assertThat(buli_1_group).isNotNull();
        assertThat(buli_1_group.getSeason()).isEqualTo(buli_2010);
        assertThat(buli_1_group.getGroupType()).isEqualTo(bundesliga_1);

        buli_2010 = seasonManagerService.addGroupType(buli_2010, bundesliga_2);
        buli_2_group = buli_2010.getGroup(bundesliga_2);
        assertThat(buli_2_group).isNotNull();
        assertThat(buli_2_group.getSeason()).isEqualTo(buli_2010);
        assertThat(buli_2_group.getGroupType()).isEqualTo(bundesliga_2);

        List<GroupEntity> groups = seasonManagerService.findGroups(buli_2010);
        assertThat(groups).hasSize(2);
        assertThat(groups).containsExactlyInAnyOrder(buli_1_group, buli_2_group);
    }

    private SeasonEntity createSeason() {
        buli_2010 = new SeasonEntity();
        buli_2010.setReference(seasonReference);
        buli_2010.setMode(SeasonType.LEAGUE);
        seasonManagerService.createSeason(buli_2010);
        assertThat(seasonManagerService.findAllSeasons()).hasSize(1);

        return buli_2010;
    }

    private void createGroupTypes() {
        bundesliga_1 = createGroupType("1. Bundesliga");
        bundesliga_2 = createGroupType("2. Bundesliga");
        assertThat(masterDataManagerService.findAllGroupTypes()).hasSize(2);
    }

    private void createTeams() {
        rwe = createTeam("RWE", "Rot-Weiss-Essen");
        schalke = createTeam("S04", "Schalke 04");
        burghausen = createTeam("Wacker", "Wacker Burghausen");
        hsv = createTeam("HSV", "Hamburger SV");
        assertThat(masterDataManagerService.findAllTeams()).hasSize(4);
    }

    private TeamEntity createTeam(final String name, final String longname) {
        TeamEntity team = new TeamEntity();
        team.setName(name);
        team.setLongName(longname);
        masterDataManagerService.createTeam(team);
        assertThat(masterDataManagerService.findTeam(name).get()).isEqualTo(team);
        return team;
    }

    private GroupTypeEntity createGroupType(final String groupTypeName) {
        GroupTypeEntity groupType = new GroupTypeEntity();
        groupType.setName(groupTypeName);
        masterDataManagerService.createGroupType(groupType);
        assertThat(masterDataManagerService.findGroupType(groupTypeName).get())
                .isEqualTo(groupType);
        return groupType;
    }

    private void createCommunity() {
        communityService.create(
                new CommunityCreateCommand(communityReference, seasonReference, "Bundesliga 2010/11", "2024", frosch));
        communityService.addMembers(communityReference, nicknames);
    }

    private void createUsers() {
        createUser(frosch, "Andre", "Winkler");
        createUser(peter, "Peter", "Groth");
        createUser(mrTipp, "Markus", "Rohloff");
    }

    private UserProfileDto createUser(Nickname nickname, String surname, String name) {
        UserCreateCommand createUserCommand = new UserCreateCommand(nickname.value(), surname, name,
                "another@email.com", null, null);
        ServiceResult<UserProfileDto> serviceResult = userService.create(createUserCommand);
        return serviceResult.orElseThrow();
    }

}
