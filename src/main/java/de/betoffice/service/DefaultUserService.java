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

import java.time.ZonedDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.betoffice.mail.NotificationType;
import de.betoffice.mail.SendUserProfileChangeMailNotification;
import de.betoffice.service.request.UserCreateCommand;
import de.betoffice.service.request.UserUpdateCommand;
import de.betoffice.service.resolver.UserResolver;
import de.betoffice.storage.time.DateTimeProvider;
import de.betoffice.storage.user.UserDao;
import de.betoffice.storage.user.entity.Nickname;
import de.betoffice.storage.user.entity.UserChangeTokenDto;
import de.betoffice.storage.user.entity.UserEntity;
import de.betoffice.storage.user.entity.UserProfileDto;
import de.betoffice.storage.user.entity.UserProfileDtoMapper;
import de.betoffice.util.LoggerFactory;
import de.betoffice.validation.ServiceResult;
import de.betoffice.validation.ValidationMessage.MessageType;
import de.betoffice.validation.ValidationMessages.ValidationMessagesBuilder;

@Service
@Transactional(readOnly = true)
public class DefaultUserService extends AbstractManagerService implements UserService {

    private static final Logger LOG = LoggerFactory.make();

    private final UserResolver userResolver;
    private final UserDao userDao;
    private final SendUserProfileChangeMailNotification sendUserProfileChangeMailNotification;
    private final DateTimeProvider dateTimeProvider;

    public DefaultUserService(
            final UserResolver userResolver,
            final UserDao userDao,
            final SendUserProfileChangeMailNotification sendUserProfileChangeMailNotification,
            final DateTimeProvider dateTimeProvider) {

        this.userResolver = userResolver;
        this.userDao = userDao;
        this.sendUserProfileChangeMailNotification = sendUserProfileChangeMailNotification;
        this.dateTimeProvider = dateTimeProvider;
    }

    @Override
    public Optional<UserProfileDto> findUser(Nickname nickname) {
        return userDao.findByNickname(nickname).map(UserProfileDtoMapper::map);
    }

    @Override
    public List<UserProfileDto> findAllUsers() {
        return userDao.findAll().stream().map(UserProfileDtoMapper::map).toList();
    }

    @Override
    public UserProfileDto findUser(long userId) {
        return Optional.ofNullable(userDao.findById(userId)).map(UserProfileDtoMapper::map)
                .orElseThrow(() -> new IllegalArgumentException("User with ID " + userId + " not found"));
    }

    @Override
    public Page<UserProfileDto> findUsers(String nicknameFilter, Pageable pageable) {
        return userDao.findAll(nicknameFilter, pageable).map(UserProfileDtoMapper::map);
    }

    @Override
    @Transactional
    public ServiceResult<UserProfileDto> create(final UserCreateCommand userCreateCommand) {
        final ValidationMessagesBuilder vmb = new ValidationMessagesBuilder();
        validateUserCreateCommand(vmb, userCreateCommand);

        if (vmb.containsAnError()) {
            return ServiceResult.failure(vmb.build());
        }

        final UserEntity userEntity = persistUser(userCreateCommand);
        return ServiceResult.success(UserProfileDtoMapper.map(userEntity));
    }

    @Override
    @Transactional
    public ServiceResult<UserProfileDto> update(final UserUpdateCommand userUpdateCommand) {
        final ValidationMessagesBuilder vmb = new ValidationMessagesBuilder();
        final Optional<UserEntity> user = userResolver.resolveUser(vmb, userUpdateCommand.nickname());
        validateUserUpdateCommand(vmb, userUpdateCommand);

        if (vmb.containsAnError()) {
            return ServiceResult.failure(vmb.build());
        }

        persistUser(user.orElseThrow(), userUpdateCommand);
        return ServiceResult.success(UserProfileDtoMapper.map(user.orElseThrow()));
    }

    @Override
    @Transactional
    public void deleteUser(final Nickname nickname) {
        userDao.findByNickname(nickname).ifPresent(u -> userDao.delete(u));
    }

    private void persistUser(UserEntity user, UserUpdateCommand userUpdateCommand) {
        user.setName(userUpdateCommand.name());
        user.setSurname(userUpdateCommand.surname());
        user.setPhone(userUpdateCommand.phone());
        user.setNotification(userUpdateCommand.emailNotification() ? NotificationType.TIPP : NotificationType.NONE);
        // Fachliche Anforderung:
        // - Änderungen an der Mail Adresse werden ohne Mail-Bestätigung übernommen, wenn diese vom Administrator durchgeführt werden.
        // - Ansonsten wird eine Mail-Bestätigung versendet.
        if (!userUpdateCommand.adminOperation()
                && hasUserChangedHisMailAddress(user, userUpdateCommand.mail())
                && user.getChangeSend() < 5) {
            user.setChangeEmail(userUpdateCommand.mail());
            user.setChangeToken(UUID.randomUUID().toString());
            user.setChangeDateTime(dateTimeProvider.currentDateTime());
            sendUserProfileChangeMailNotification.send(user);
            user.incrementChangeSend();
        } else {
            user.setEmail(userUpdateCommand.mail());
            user.abortEmailChange();
        }
    }

    private boolean hasUserChangedHisMailAddress(final UserEntity user, final String newMailAddress) {
        return !Objects.equals(user.getEmail(), newMailAddress);
    }

    @Override
    @Transactional
    public ServiceResult<UserProfileDto> confirmMailAddressChange(final String changeToken) {
        final ServiceResult<UserChangeTokenDto> userByChangeToken = findUserByChangeToken(changeToken);
        if (userByChangeToken.isFailure()) {
            return ServiceResult.failureWithFormattedError(MessageType.USER_NOT_FOUND, changeToken);
        }

        final ServiceResult<UserProfileDto> confirmMailAddressChange = confirmMailAddressChange(
                userByChangeToken.orElseThrow());

        return confirmMailAddressChange;
    }

    ServiceResult<UserChangeTokenDto> findUserByChangeToken(final String changeToken) {
        final Optional<UserEntity> userEntity = userDao.findByChangeToken(changeToken);
        return ServiceResult.of(userEntity.map(ue -> new UserChangeTokenDto(ue.getNickname(), ue.getChangeToken())));
    }

    ServiceResult<UserProfileDto> confirmMailAddressChange(final UserChangeTokenDto userChangeTokenDto) {
        final Optional<UserEntity> optionalUser = userDao.findByNickname(userChangeTokenDto.nickname());
        if (optionalUser.isEmpty()) {
            return ServiceResult.failureWithFormattedError(MessageType.USER_NOT_FOUND,
                    userChangeTokenDto.nickname().toString());
        }

        final UserEntity user = optionalUser.get();
        if (Objects.equals(userChangeTokenDto.changeToken(), user.getChangeToken())) {
            final var changeDateTime = user.getChangeDateTime();
            final ZonedDateTime changeDateTimePlusTenMinutes = changeDateTime.plusMinutes(10);
            // --- mailChange --- +10m --- now
            final var now = dateTimeProvider.currentDateTime();
            if (changeDateTime.isAfter(now)) {
                return ServiceResult.failure(MessageType.EMAIL_CHANGE_DATETIME_IS_IN_THE_FUTURE);
            } else if (now.isBefore(changeDateTimePlusTenMinutes)) {
                user.acceptEmailChange();
            } else {
                return ServiceResult.failure(MessageType.EMAIL_CHANGE_DATETIME_EXPIRED);
            }
        } else {
            LOG.warn("Unable to confirm email change. ChangeTokens are different. {} vs {}",
                    userChangeTokenDto.changeToken(),
                    user.getChangeToken());
            return ServiceResult.failure(MessageType.EMAIL_CHANGE_TOKEN_MISMATCH);
        }

        return ServiceResult.success(UserProfileDtoMapper.map(user));
    }

    @Override
    @Transactional
    public Optional<UserProfileDto> abortMailAddressChange(final Nickname nickname) {
        return userDao.findByNickname(nickname)
                .map(u -> u.abortEmailChange())
                .map(UserProfileDtoMapper::map);
    }

    @Override
    @Transactional
    public Optional<UserProfileDto> resubmitConfirmationMail(final Nickname nickname) {
        return userDao.findByNickname(nickname)
                .filter(u -> u.getChangeSend() < 5)
                .map(u -> sendUserProfileChangeMailNotification.send(u))
                .map(UserProfileDtoMapper::map);
    }

    private UserEntity persistUser(UserCreateCommand userCreateCommand) {
        final UserEntity user = new UserEntity();
        user.setNickname(Nickname.of(userCreateCommand.nickname()));
        user.setEmail(userCreateCommand.email());
        user.setName(userCreateCommand.lastName());
        user.setSurname(userCreateCommand.firstName());
        user.setAdmin(false);
        user.setAutomat(false);
        user.setNotification(NotificationType.TIPP);
        user.setPassword(userCreateCommand.password());
        user.setPhone(userCreateCommand.phone());
        user.setTitle(null);
        userDao.persist(user);
        return user;
    }

    private ValidationMessagesBuilder validateUserCreateCommand(final ValidationMessagesBuilder vmb,
            final UserCreateCommand userCreateCommand) {

        validateNickname(vmb, userCreateCommand.nickname());
        if (StringUtils.isBlank(userCreateCommand.firstName())) {
            vmb.addError(MessageType.USER_SURNAME_IS_NOT_SET);
        }
        if (StringUtils.isBlank(userCreateCommand.lastName())) {
            vmb.addError(MessageType.USER_NAME_IS_NOT_SET);
        }
        if (StringUtils.isBlank(userCreateCommand.email())) {
            vmb.addError(MessageType.USER_MAIL_IS_NOT_SET);
        }
        if (!isValidEmail(userCreateCommand.email())) {
            vmb.addError(MessageType.USER_MAIL_IS_NOT_VALID);
        }
        return vmb;
    }

    private ValidationMessagesBuilder validateUserUpdateCommand(final ValidationMessagesBuilder vmb,
            final UserUpdateCommand userUpdateCommand) {

        if (StringUtils.isBlank(userUpdateCommand.name())) {
            vmb.addError(MessageType.USER_NAME_IS_NOT_SET);
        }
        if (StringUtils.isBlank(userUpdateCommand.surname())) {
            vmb.addError(MessageType.USER_SURNAME_IS_NOT_SET);
        }
        if (StringUtils.isBlank(userUpdateCommand.mail())) {
            vmb.addError(MessageType.USER_MAIL_IS_NOT_SET);
        }
        if (!isValidEmail(userUpdateCommand.mail())) {
            vmb.addError(MessageType.USER_MAIL_IS_NOT_VALID);
        }
        return vmb;
    }

    private ValidationMessagesBuilder validateNickname(final ValidationMessagesBuilder vmb, final String nickname) {
        if (StringUtils.isBlank(nickname)) {
            vmb.addError(MessageType.USER_NICKNAME_IS_NOT_SET);
        } else if (!nickname.equals(StringUtils.trim(nickname))) {
            vmb.addFormattedMessage(MessageType.USER_NICKNAME_CONTAINS_WHITESPACES_AT_THE_BEGINNING_OR_END);
        } else {
            final List<UserEntity> lowerCaseNickname = userDao.findLowerCaseNickname(nickname);
            if (!lowerCaseNickname.isEmpty()) {
                vmb.addFormattedMessage(MessageType.USER_NICKNAME_ALREADY_EXISTS, nickname);
            }
        }
        return vmb;
    }

    private boolean isValidEmail(String email) {
        return email != null && email.matches("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+$");
    }

}
