/*
 * =============================================================================
 * Project betoffice-storage Copyright (c) 2000-2026 by Andre Winkler. All
 * rights reserved.
 * =============================================================================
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

package de.betoffice.service;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import de.betoffice.service.request.UserCreateCommand;
import de.betoffice.service.request.UserUpdateCommand;
import de.betoffice.storage.user.entity.Nickname;
import de.betoffice.storage.user.entity.UserProfileDto;
import de.betoffice.validation.ServiceResult;

public interface UserService {

    /**
     * Find all users.
     * 
     * @param  nicknameFilter a nickname filter
     * @param  pageable       paging parameter
     * @return                list of users
     */
    Page<UserProfileDto> findUsers(String nicknameFilter, Pageable pageable);

    /**
     * Liefert alle bekannten Teilnehmer zurück.
     *
     * @return Die bekannten Teilnehmer.
     */
    List<UserProfileDto> findAllUsers();

    /**
     * Sucht nach einem Teilnehmer.
     * 
     * @param  userId Die Teilnehmer ID
     * @return        Ein Teilnehmer
     */
    UserProfileDto findUser(long userId);

    /**
     * Find a user by nickname.
     *
     * @param  nickname user identified by nickname
     * @return          a user
     */
    Optional<UserProfileDto> findUser(Nickname nickname);

    /**
     * Neuanlage eines Teilnehmers.
     *
     * @param user Ein Teilnehmer.
     */
    ServiceResult<UserProfileDto> create(UserCreateCommand user);

    /**
     * Löschen eines Teilnehmers. Ein Teilnehmer kann nur gelöscht werden, wenn dieser keiner Meisterschaft zugeordnet
     * ist.
     * 
     * @param nickname Ein Teilnehmer.
     */
    void deleteUser(Nickname nickname);

    /**
     * Aktualisierung der Daten eines Teilnehmers. Der sogenannte 'Nickname' eines Nutzers kann nicht geändert werden.
     *
     * TODO: Dafür benöitge ich eine seperate Methode. Oder erst gar nicht anbieten!
     *
     * @param userUpdateCommand Die neuen Daten eines Teilnehmers.
     */
    ServiceResult<UserProfileDto> update(UserUpdateCommand userUpdateCommand);

    /**
     * Versendet die Bestätigungs Mail noch einmal an das neue Email Postfach.
     * 
     * @param  nickname Nutzerkürzel
     * @return          Der betroffene Nutzer
     */
    Optional<UserProfileDto> resubmitConfirmationMail(Nickname nickname);

    /**
     * Bestätigt die Änderung der Mail Adresse.
     *
     * @param  changeToken Das Token mit der Nutzer seine Mail-Änderung quittieren kann.
     * @return             Der geänderte Nutzer
     */
    ServiceResult<UserProfileDto> confirmMailAddressChange(String changeToken);

    /**
     * Nimmt den Email-Änderungswunsch wieder zurück.
     * 
     * @param  nickanme Das Nutzerkürzel des Nutzers, der seine Mail-Änderung zurücknehmen möchte.
     * @return          Der nicht geänderte Nutzer
     */
    Optional<UserProfileDto> abortMailAddressChange(Nickname nickname);

}
