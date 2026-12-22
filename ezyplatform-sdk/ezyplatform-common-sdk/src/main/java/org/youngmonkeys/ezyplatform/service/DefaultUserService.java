/*
 * Copyright 2022 youngmonkeys.org
 * 
 * Licensed under the ezyplatform, Version 1.0.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * 
 *     https://youngmonkeys.org/licenses/ezyplatform-1.0.0.txt
 * 
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
*/

package org.youngmonkeys.ezyplatform.service;

import com.tvd12.ezyfox.io.EzyStrings;
import lombok.AllArgsConstructor;
import org.youngmonkeys.ezyplatform.converter.DefaultEntityToModelConverter;
import org.youngmonkeys.ezyplatform.converter.DefaultModelToEntityConverter;
import org.youngmonkeys.ezyplatform.converter.DefaultResultToModelConverter;
import org.youngmonkeys.ezyplatform.entity.AccessTokenStatus;
import org.youngmonkeys.ezyplatform.entity.User;
import org.youngmonkeys.ezyplatform.entity.UserAccessToken;
import org.youngmonkeys.ezyplatform.exception.UserAccessTokenExpiredException;
import org.youngmonkeys.ezyplatform.exception.UserInvalidAccessTokenException;
import org.youngmonkeys.ezyplatform.exception.UserNotFoundException;
import org.youngmonkeys.ezyplatform.exception.UserWaiting2FaAccessTokenException;
import org.youngmonkeys.ezyplatform.manager.AccessTokenTypeManager;
import org.youngmonkeys.ezyplatform.model.UserAccessTokenModel;
import org.youngmonkeys.ezyplatform.model.UserModel;
import org.youngmonkeys.ezyplatform.model.UserNameModel;
import org.youngmonkeys.ezyplatform.model.UuidNameModel;
import org.youngmonkeys.ezyplatform.repo.UserAccessTokenRepository;
import org.youngmonkeys.ezyplatform.repo.UserRepository;
import org.youngmonkeys.ezyplatform.result.IdNameResult;
import org.youngmonkeys.ezyplatform.result.IdResult;
import org.youngmonkeys.ezyplatform.result.IdUuidNameResult;
import org.youngmonkeys.ezyplatform.result.IdUuidResult;
import org.youngmonkeys.ezyplatform.result.LocalDateTimeResult;
import org.youngmonkeys.ezyplatform.result.PhoneResult;
import org.youngmonkeys.ezyplatform.result.StatusResult;
import org.youngmonkeys.ezyplatform.time.ClockProxy;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static com.tvd12.ezyfox.io.EzyLists.newArrayList;
import static com.tvd12.ezyfox.io.EzyStrings.isBlank;
import static com.tvd12.ezyfox.util.Next.limit;
import static org.youngmonkeys.ezyplatform.constant.CommonConstants.NULL_STRING;
import static org.youngmonkeys.ezyplatform.constant.CommonConstants.ZERO_LONG;
import static org.youngmonkeys.ezyplatform.util.AccessTokenStorages.pickHashedFirst;
import static org.youngmonkeys.ezyplatform.util.AccessTokenStorages.toLookupTokens;
import static org.youngmonkeys.ezyplatform.util.AccessTokenStorages.toStoredToken;
import static org.youngmonkeys.ezyplatform.util.StringConverters.trimOrNull;

@SuppressWarnings("MethodCount")
@AllArgsConstructor
public class DefaultUserService implements UserService {

    private final ClockProxy clock;
    private final UserAccessTokenService accessTokenService;
    private final UserRepository userRepository;
    private final UserAccessTokenRepository accessTokenRepository;
    private final DefaultEntityToModelConverter entityToModelConverter;
    private final DefaultModelToEntityConverter modelToEntityConverter;
    private final DefaultResultToModelConverter resultToModelConverter;

    public UserAccessTokenModel newUserAccessToken(
        long userId,
        String tokenType,
        long tokenExpiredTime,
        TimeUnit tokenExpiredTimeUnit,
        String status
    ) {
        return issueUserAccessToken(
            userId,
            tokenType,
            status,
            tokenExpiredTime,
            tokenExpiredTimeUnit,
            AccessTokenTypeManager.getInstance().isHashedTokenType(tokenType)
        );
    }

    public UserAccessTokenModel issueUserAccessToken(
        long userId,
        String tokenType,
        String status,
        long tokenExpiredTime,
        TimeUnit tokenExpiredTimeUnit,
        boolean hashed
    ) {
        String accessToken = accessTokenService.generateAccessToken(
            userId
        );
        UserAccessToken entity = modelToEntityConverter
            .toUserAccessTokenEntity(
                userId,
                toStoredToken(
                    accessToken,
                    hashed,
                    accessTokenService.getAccessTokenStorageMode()
                ),
                tokenType,
                tokenExpiredTime,
                tokenExpiredTimeUnit,
                status
            );
        accessTokenRepository.save(entity);
        return entityToModelConverter.toModel(entity, accessToken);
    }

    protected UserAccessToken getAccessTokenEntityByAccessToken(
        String accessToken
    ) {
        List<String> lookupTokens = toLookupTokens(accessToken);
        if (lookupTokens.isEmpty()) {
            return null;
        }
        return pickHashedFirst(
            accessTokenRepository.findByTokenIn(lookupTokens),
            UserAccessToken::getToken
        );
    }

    public void updateUserEmail(
        long userId,
        String email
    ) {
        User user = getUserEntityByIdOrThrow(userId);
        user.setEmail(trimOrNull(email));
        user.setUpdatedAt(clock.nowDateTime());
        userRepository.save(user);
    }

    public void updateUserPhone(
        long userId,
        String phone
    ) {
        User user = getUserEntityByIdOrThrow(userId);
        user.setPhone(trimOrNull(phone));
        user.setUpdatedAt(clock.nowDateTime());
        userRepository.save(user);
    }

    public void updateUserDisplayName(
        long userId,
        String displayName
    ) {
        User user = getUserEntityByIdOrThrow(userId);
        user.setDisplayName(trimOrNull(displayName));
        user.setUpdatedAt(clock.nowDateTime());
        userRepository.save(user);
    }

    public void removeUserAccessToken(
        long userId
    ) {
        accessTokenRepository.deleteByUserId(userId);
    }

    public void removeUserAccessToken(
        String accessToken
    ) {
        List<String> lookupTokens = toLookupTokens(accessToken);
        if (lookupTokens.isEmpty()) {
            return;
        }
        accessTokenRepository.deleteByTokenIn(lookupTokens);
    }

    public void removeUserAccessToken(
        long userId,
        String accessToken
    ) {
        List<String> lookupTokens = toLookupTokens(accessToken);
        if (lookupTokens.isEmpty()) {
            return;
        }
        accessTokenRepository.deleteByTokenInAndUserId(
            lookupTokens,
            userId
        );
    }

    public List<String> getAllUserStatuses() {
        return userRepository
            .findAllUserStatuses()
            .stream()
            .map(StatusResult::getStatus)
            .filter(EzyStrings::isNotBlank)
            .collect(Collectors.toList());
    }

    @Override
    public UserModel getUserById(long id) {
        return userRepository.findByIdOptional(id)
            .map(entityToModelConverter::toModel)
            .orElse(null);
    }

    @Override
    public UserModel getUserByUuid(String uuid) {
        return userRepository.findByFieldOptional("uuid", uuid)
            .map(entityToModelConverter::toModel)
            .orElse(null);
    }

    @Override
    public UserModel getUserByUsername(String username) {
        return userRepository.findByFieldOptional("username", username)
            .map(entityToModelConverter::toModel)
            .orElse(null);
    }

    @Override
    public UserModel getUserByEmail(String email) {
        return userRepository.findByFieldOptional("email", email)
            .map(entityToModelConverter::toModel)
            .orElse(null);
    }

    @Override
    public UserModel getUserByPhone(String phone) {
        return userRepository.findByFieldOptional("phone", phone)
            .map(entityToModelConverter::toModel)
            .orElse(null);
    }

    @Override
    public UserModel getUserByAccessToken(
        String accessToken,
        Set<String> tokenTypes
    ) {
        long userId = validateUserAccessToken(
            accessToken,
            tokenTypes
        );
        return getUserById(userId);
    }

    @Override
    public String getUserStatusById(long userId) {
        StatusResult result = userRepository
            .findStatusById(userId);
        return result != null
            ? result.getStatus()
            : NULL_STRING;
    }

    @Override
    public List<UserModel> getUserListByIds(
        Collection<Long> userIds
    ) {
        if (userIds.isEmpty()) {
            return Collections.emptyList();
        }
        return newArrayList(
            userRepository.findListByIds(userIds),
            entityToModelConverter::toModel
        );
    }

    @Override
    public List<UserModel> getUserListByUsernames(
        Collection<String> usernames
    ) {
        if (usernames.isEmpty()) {
            return Collections.emptyList();
        }
        return newArrayList(
            userRepository.findByUsernameIn(usernames),
            entityToModelConverter::toModel
        );
    }

    @Override
    public List<UserModel> getUserListByPhones(
        Collection<String> phones
    ) {
        if (phones.isEmpty()) {
            return Collections.emptyList();
        }
        return newArrayList(
            userRepository.findByPhoneIn(phones),
            entityToModelConverter::toModel
        );
    }

    @Override
    public List<UserModel> getUserListByEmails(
        Collection<String> emails
    ) {
        if (emails.isEmpty()) {
            return Collections.emptyList();
        }
        return newArrayList(
            userRepository.findByEmailIn(emails),
            entityToModelConverter::toModel
        );
    }

    @Override
    public List<UserModel> getUserListByUuids(
        Collection<String> uuids
    ) {
        if (uuids.isEmpty()) {
            return Collections.emptyList();
        }
        return newArrayList(
            userRepository.findByUuidIn(uuids),
            entityToModelConverter::toModel
        );
    }

    @Override
    public UserNameModel getUsernameById(long userId) {
        return resultToModelConverter.toUserNameModel(
            userRepository.findUserIdAndNameById(userId)
        );
    }

    @Override
    public UserNameModel getUsernameByUsername(
        String username
    ) {
        return resultToModelConverter.toUserNameModel(
            userRepository.findUserIdAndNameByUsername(
                username
            )
        );
    }

    public Map<Long, UserNameModel> getUsernameMapByIds(
        Collection<Long> userIds
    ) {
        if (userIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<IdNameResult> results = userRepository
            .findUserIdAndNameByIds(userIds);
        return results.stream()
            .collect(
                Collectors.toMap(
                    IdNameResult::getId,
                    resultToModelConverter::toUserNameModel
                )
            );
    }

    @Override
    public Map<String, UserNameModel> getUsernameMapByUsernames(
        Collection<String> userNames
    ) {
        if (userNames.isEmpty()) {
            return Collections.emptyMap();
        }
        List<IdNameResult> results = userRepository
            .findUserIdAndNameByUsernames(userNames);
        return results.stream()
            .collect(
                Collectors.toMap(
                    IdNameResult::getUsername,
                    resultToModelConverter::toUserNameModel
                )
            );
    }

    @Override
    public UuidNameModel getUserUuidNameById(long userId) {
        return resultToModelConverter.toModel(
            userRepository.findUserUuidNameById(userId)
        );
    }

    @Override
    public Map<Long, UuidNameModel> getUserUuidNameMapByIds(
        Collection<Long> userIds
    ) {
        if (userIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return userRepository.findUserUuidNamesByIds(userIds)
            .stream()
            .collect(
                Collectors.toMap(
                    IdUuidNameResult::getId,
                    resultToModelConverter::toModel
                )
            );
    }

    @Override
    public UuidNameModel getUserUuidNameByUuid(String uuid) {
        return resultToModelConverter.toModel(
            userRepository.findUserUuidNameByUuid(uuid)
        );
    }

    @Override
    public long getUserIdByUsername(String username) {
        IdResult result = userRepository
            .findUserIdByUsername(username);
        return result != null ? result.getId() : 0L;
    }

    @Override
    public long getUserIdByEmail(String email) {
        IdResult result = userRepository.findUserIdByEmail(email);
        return result != null ? result.getId() : 0L;
    }

    @Override
    public long getUserIdByPhone(String phone) {
        IdResult result = userRepository.findUserIdByPhone(phone);
        return result != null ? result.getId() : 0L;
    }

    @Override
    public Long getUserIdByUuid(String uuid) {
        IdResult result = userRepository.findUserIdByUuid(uuid);
        return result != null ? result.getId() : null;
    }

    @Override
    public long getUserCreatedAtById(long userId) {
        LocalDateTimeResult result = userRepository
            .findCreatedAtById(userId);
        if (result == null) {
            return ZERO_LONG;
        }
        LocalDateTime value = result.getValue();
        return value != null
            ? clock.toTimestamp(value)
            : ZERO_LONG;
    }

    @Override
    public Map<String, Long> getUserIdMapByUuids(
        Collection<String> uuids
    ) {
        if (uuids.isEmpty()) {
            return Collections.emptyMap();
        }
        return userRepository.findUserIdsByUuids(uuids)
            .stream()
            .collect(
                Collectors.toMap(
                    IdUuidResult::getUuid,
                    IdUuidResult::getId
                )
            );
    }

    @Override
    public Long getUserIdByAccessToken(
        String accessToken,
        Set<String> tokenTypes
    ) {
        if (accessToken != null) {
            UserAccessToken entity =
                getAccessTokenEntityByAccessToken(accessToken);
            if (entity != null
                && tokenTypes.contains(entity.getTokenType())
                && !AccessTokenStatus.WAITING_2FA.equalsValue(entity.getStatus())
            ) {
                return entity.getUserId();
            }
        }
        return null;
    }

    @Override
    public String getPhoneByUserId(
        long userId
    ) {
        PhoneResult result = userRepository
            .findPhoneByUserId(userId);
        return result != null
            ? result.getPhone()
            : NULL_STRING;
    }

    @Override
    public long validateUserAccessToken(
        String accessToken,
        Set<String> tokenTypes
    ) {
        return getAccessTokenEntityOrThrowByAccessToken(
            accessToken,
            tokenTypes,
            Boolean.TRUE
        ).getUserId();
    }

    @Override
    public UserAccessTokenModel getUserAccessTokenByAccessToken(
        String accessToken
    ) {
        return entityToModelConverter.toModel(
            getAccessTokenEntityByAccessToken(accessToken),
            accessToken
        );
    }

    @Override
    public UserAccessTokenModel getUserAccessTokenOrThrowByAccessToken(
        String accessToken,
        Set<String> tokenTypes,
        boolean verifyStatus
    ) {
        return entityToModelConverter.toModel(
            getAccessTokenEntityOrThrowByAccessToken(
                accessToken,
                tokenTypes,
                verifyStatus
            ),
            accessToken
        );
    }

    protected UserAccessToken getAccessTokenEntityOrThrowByAccessToken(
        String accessToken,
        Set<String> tokenTypes,
        boolean verifyStatus
    ) {
        if (isBlank(accessToken)) {
            throw new UserInvalidAccessTokenException(accessToken);
        }
        long userId = accessTokenService.extractUserId(accessToken);
        if (userId <= ZERO_LONG) {
            throw new UserInvalidAccessTokenException(accessToken);
        }
        UserAccessToken entity = getAccessTokenEntityByAccessToken(
            accessToken
        );
        if (entity == null) {
            throw new UserInvalidAccessTokenException(accessToken);
        }
        String tokenType = entity.getTokenType();
        if (!tokenTypes.isEmpty()
            && isBlank(tokenType)
            || !tokenTypes.contains(tokenType)
        ) {
            throw new UserInvalidAccessTokenException(accessToken);
        }
        if (userId != entity.getUserId()) {
            throw new UserInvalidAccessTokenException(accessToken);
        }
        String status = entity.getStatus();
        if (verifyStatus
            && !AccessTokenStatus.ACTIVATED.equalsValue(status)
            && !AccessTokenStatus.ACTIVATED_2FA.equalsValue(status)
        ) {
            if (AccessTokenStatus.WAITING_2FA.equalsValue(status)) {
                throw new UserWaiting2FaAccessTokenException(
                    accessToken
                );
            }
            throw new UserInvalidAccessTokenException(accessToken);
        }
        LocalDateTime now = clock.nowDateTime();
        if (now.isAfter(entity.getExpiredAt())) {
            throw new UserAccessTokenExpiredException(accessToken);
        }
        return entity;
    }

    @Override
    public boolean containsUserById(long id) {
        return userRepository.containsById(id);
    }

    @Override
    public boolean containsUserByUsername(String username) {
        return userRepository.containsByField(
            "username",
            username
        );
    }

    @Override
    public List<UserNameModel> simpleSearch(
        Collection<String> keywords,
        int limit
    ) {
        List<IdNameResult> results = userRepository
            .findUsernameByUniqueKeywords(
                keywords,
                limit(limit)
            );
        if (results.isEmpty()) {
            results = userRepository.findUsernameByKeywords(
                keywords,
                limit(limit)
            );
        }
        return newArrayList(
            results,
            resultToModelConverter::toUserNameModel
        );
    }

    @Override
    public List<UserNameModel> simpleSearchWithKeywordPrefix(
        String keywordPrefix,
        int limit
    ) {
        List<IdNameResult> results = userRepository
            .findUsernameByKeywordPrefix(
                keywordPrefix,
                limit(limit)
            );
        return newArrayList(
            results,
            resultToModelConverter::toUserNameModel
        );
    }

    @Override
    public List<UserNameModel> simpleSearchWithRoleIds(
        Collection<Long> roleIds,
        Collection<String> keywords,
        int limit
    ) {
        return newArrayList(
            userRepository.findUsernameByKeywordsAndRoleIds(
                roleIds,
                keywords,
                limit(limit)
            ),
            resultToModelConverter::toUserNameModel
        );
    }

    @Override
    public List<UserNameModel> simpleSearchWithRoleIdsAndKeywordPrefix(
        Collection<Long> roleIds,
        String keywordPrefix,
        int limit
    ) {
        return newArrayList(
            userRepository.findUsernameByKeywordPrefixAndRoleIds(
                roleIds,
                keywordPrefix,
                limit(limit)
            ),
            resultToModelConverter::toUserNameModel
        );
    }

    @Override
    public List<UserNameModel> simpleSearchWithRoleNames(
        Collection<String> roleNames,
        Collection<String> keywords,
        int limit
    ) {
        return newArrayList(
            userRepository.findUsernameByKeywordsAndRoleNames(
                roleNames,
                keywords,
                limit(limit)
            ),
            resultToModelConverter::toUserNameModel
        );
    }

    @Override
    public List<UserNameModel> simpleSearchWithRoleNamesAndKeywordPrefix(
        Collection<String> roleNames,
        String keywordPrefix,
        int limit
    ) {
        return newArrayList(
            userRepository.findUsernameByKeywordPrefixAndRoleNames(
                roleNames,
                keywordPrefix,
                limit(limit)
            ),
            resultToModelConverter::toUserNameModel
        );
    }

    @Override
    public long countUsersByStatus(String status) {
        return userRepository.countByStatus(status);
    }

    protected String toStoredSecret(String secret) {
        return toStoredToken(
            secret,
            true,
            accessTokenService.getAccessTokenStorageMode()
        );
    }

    protected User getUserEntityByIdOrThrow(long userId) {
        User entity = userRepository.findById(userId);
        if (entity == null) {
            throw new UserNotFoundException(userId);
        }
        return entity;
    }
}
