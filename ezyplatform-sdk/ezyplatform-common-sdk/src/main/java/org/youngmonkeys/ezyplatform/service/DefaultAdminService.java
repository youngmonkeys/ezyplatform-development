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
import org.youngmonkeys.ezyplatform.entity.AdminAccessToken;
import org.youngmonkeys.ezyplatform.exception.AdminAccessTokenExpiredException;
import org.youngmonkeys.ezyplatform.exception.AdminInvalidAccessTokenException;
import org.youngmonkeys.ezyplatform.exception.AdminWaiting2FaAccessTokenException;
import org.youngmonkeys.ezyplatform.manager.AccessTokenTypeManager;
import org.youngmonkeys.ezyplatform.model.*;
import org.youngmonkeys.ezyplatform.repo.AdminAccessTokenRepository;
import org.youngmonkeys.ezyplatform.repo.AdminRepository;
import org.youngmonkeys.ezyplatform.result.IdNameResult;
import org.youngmonkeys.ezyplatform.result.IdResult;
import org.youngmonkeys.ezyplatform.result.IdUuidNameResult;
import org.youngmonkeys.ezyplatform.result.StatusResult;
import org.youngmonkeys.ezyplatform.time.ClockProxy;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static com.tvd12.ezyfox.io.EzyMaps.newHashMap;
import static com.tvd12.ezyfox.io.EzyStrings.isBlank;
import static org.youngmonkeys.ezyplatform.constant.CommonConstants.ZERO_LONG;
import static org.youngmonkeys.ezyplatform.util.AccessTokenStorages.pickHashedFirst;
import static org.youngmonkeys.ezyplatform.util.AccessTokenStorages.toLookupTokens;
import static org.youngmonkeys.ezyplatform.util.AccessTokenStorages.toStoredToken;

@AllArgsConstructor
public class DefaultAdminService implements AdminService {

    private final ClockProxy clock;
    private final AdminAccessTokenService accessTokenService;
    private final AdminRepository adminRepository;
    private final AdminAccessTokenRepository accessTokenRepository;
    private final DefaultEntityToModelConverter entityToModelConverter;
    private final DefaultModelToEntityConverter modelToEntityConverter;
    private final DefaultResultToModelConverter resultToModelConverter;

    public AdminAccessTokenModel issueAdminAccessToken(
        long adminId,
        String tokenType,
        String status,
        long tokenExpiredTime,
        TimeUnit tokenExpiredTimeUnit
    ) {
        return issueAdminAccessToken(
            adminId,
            tokenType,
            status,
            tokenExpiredTime,
            tokenExpiredTimeUnit,
            AccessTokenTypeManager.getInstance().isHashedTokenType(tokenType)
        );
    }

    public AdminAccessTokenModel issueAdminAccessToken(
        long adminId,
        String tokenType,
        String status,
        long tokenExpiredTime,
        TimeUnit tokenExpiredTimeUnit,
        boolean hashed
    ) {
        String accessToken = accessTokenService.generateAccessToken(
            adminId
        );
        AdminAccessToken entity = modelToEntityConverter
            .toAdminAccessTokenEntity(
                adminId,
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

    public void removeAdminAccessToken(
        String accessToken
    ) {
        List<String> lookupTokens = toLookupTokens(accessToken);
        if (lookupTokens.isEmpty()) {
            return;
        }
        accessTokenRepository.deleteByTokenIn(lookupTokens);
    }

    public void removeAdminAccessToken(
        long adminId,
        String accessToken
    ) {
        List<String> lookupTokens = toLookupTokens(accessToken);
        if (lookupTokens.isEmpty()) {
            return;
        }
        accessTokenRepository.deleteByTokenInAndAdminId(
            lookupTokens,
            adminId
        );
    }

    protected AdminAccessToken getAccessTokenEntityByAccessToken(
        String accessToken
    ) {
        List<String> lookupTokens = toLookupTokens(accessToken);
        if (lookupTokens.isEmpty()) {
            return null;
        }
        return pickHashedFirst(
            accessTokenRepository.findByTokenIn(lookupTokens),
            AdminAccessToken::getToken
        );
    }

    @Override
    public AdminModel getAdminById(long adminId) {
        return entityToModelConverter.toModel(
            adminRepository.findById(adminId)
        );
    }

    @Override
    public Optional<AdminModel> getAdminByIdOptional(
        long adminId
    ) {
        return adminRepository
            .findByIdOptional(adminId)
            .map(entityToModelConverter::toModel);
    }

    @Override
    public AdminModel getAdminByUuid(String uuid) {
        return entityToModelConverter.toModel(
            adminRepository.findByField("uuid", uuid)
        );
    }

    @Override
    public Optional<AdminModel> getAdminByUuidOptional(
        String uuid
    ) {
        return adminRepository
            .findByFieldOptional("uuid", uuid)
            .map(entityToModelConverter::toModel);
    }

    @Override
    public AdminModel getAdminByUsername(String username) {
        return entityToModelConverter.toModel(
            adminRepository.findByField("username", username)
        );
    }

    @Override
    public Optional<AdminModel> getAdminByUsernameOptional(
        String username
    ) {
        return adminRepository
            .findByFieldOptional("username", username)
            .map(entityToModelConverter::toModel);
    }

    @Override
    public AdminNameModel getAdminNameById(long adminId) {
        return resultToModelConverter.toAdminNameModel(
            adminRepository.findAdminNameById(adminId)
        );
    }

    @Override
    public Map<Long, AdminNameModel> getAdminNameMapByIds(
        Collection<Long> adminIds
    ) {
        if (adminIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return adminRepository.findAdminNamesByIds(adminIds)
            .stream()
            .collect(
                Collectors.toMap(
                    IdNameResult::getId,
                    resultToModelConverter::toAdminNameModel
                )
            );
    }

    @Override
    public UuidNameModel getAdminUuidNameById(long adminId) {
        return resultToModelConverter.toModel(
            adminRepository.findAdminUuidNameById(adminId)
        );
    }

    @Override
    public Map<Long, UuidNameModel> getAdminUuidNameMapByIds(
        Collection<Long> adminIds
    ) {
        if (adminIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return adminRepository.findAdminUuidNamesByIds(adminIds)
            .stream()
            .collect(
                Collectors.toMap(
                    IdUuidNameResult::getId,
                    resultToModelConverter::toModel
                )
            );
    }

    @Override
    public AvatarCoverImageIdsModel getAdminAvatarCoverImageIdsById(
        long adminId
    ) {
        return resultToModelConverter.toModel(
            adminRepository.findAdminAvatarCoverImageIdsById(
                adminId
            )
        );
    }

    @Override
    public UuidNameModel getAdminUuidNameByUuid(String uuid) {
        return resultToModelConverter.toModel(
            adminRepository.findAdminUuidNameByUuid(uuid)
        );
    }

    @Override
    public Long getAdminIdByUuid(String uuid) {
        IdResult result = adminRepository.findAdminIdByUuid(uuid);
        return result != null ? result.getId() : null;
    }

    @Override
    public AdminModel getAdminByAccessToken(
        String accessToken,
        Set<String> tokenTypes
    ) {
        long adminId = validateAdminAccessToken(
            accessToken,
            tokenTypes
        );
        return getAdminById(adminId);
    }

    @Override
    public Long getAdminIdByAccessToken(
        String accessToken,
        Set<String> tokenTypes
    ) {
        if (accessToken != null) {
            AdminAccessToken entity = getAccessTokenEntityByAccessToken(
                accessToken
            );
            if (entity != null
                && tokenTypes.contains(entity.getTokenType())
            ) {
                return entity.getAdminId();
            }
        }
        return null;
    }

    @Override
    public List<AdminModel> getAdminsByIds(
        Collection<Long> ids
    ) {
        if (ids.isEmpty()) {
            return Collections.emptyList();
        }
        return adminRepository
            .findListByIds(ids)
            .stream()
            .map(entityToModelConverter::toModel)
            .collect(Collectors.toList());
    }

    @Override
    public List<AdminModel> getAdminsByUuids(
        Collection<String> uuids
    ) {
        if (uuids.isEmpty()) {
            return Collections.emptyList();
        }
        return adminRepository
            .findByUuidIn(uuids)
            .stream()
            .map(entityToModelConverter::toModel)
            .collect(Collectors.toList());
    }

    @Override
    public Map<String, AdminModel> getAdminMapByUuids(
        Collection<String> uuids
    ) {
        return newHashMap(
            getAdminsByUuids(uuids),
            AdminModel::getUuid
        );
    }

    @Override
    public AdminModel getAdminByEmail(String email) {
        return entityToModelConverter.toModel(
            adminRepository.findByField("email", email)
        );
    }

    @Override
    public AdminModel getAdminByPhone(String phone) {
        return adminRepository
            .findByFieldOptional("phone", phone)
            .map(entityToModelConverter::toModel)
            .orElse(null);
    }

    @Override
    public AdminModel getAdminByUsernameOrEmail(
        String usernameOrEmail
    ) {
        AdminModel admin = getAdminByUsername(usernameOrEmail);
        if (admin == null) {
            admin = getAdminByEmail(usernameOrEmail);
        }
        return admin;
    }

    @Override
    public List<String> getAllAdminStatuses() {
        return adminRepository
            .findAllAdminStatuses()
            .stream()
            .map(StatusResult::getStatus)
            .filter(EzyStrings::isNotBlank)
            .collect(Collectors.toList());
    }

    @Override
    public long validateAdminAccessToken(
        String accessToken,
        Set<String> tokenTypes
    ) {
        return getAccessTokenEntityOrThrowByAccessToken(
            accessToken,
            tokenTypes,
            Boolean.TRUE
        ).getAdminId();
    }

    @Override
    public AdminAccessTokenModel getAdminAccessTokenByAccessToken(
        String accessToken
    ) {
        return entityToModelConverter.toModel(
            getAccessTokenEntityByAccessToken(accessToken),
            accessToken
        );
    }

    @Override
    public AdminAccessTokenModel getAdminAccessTokenOrThrowByAccessToken(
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

    protected AdminAccessToken getAccessTokenEntityOrThrowByAccessToken(
        String accessToken,
        Set<String> tokenTypes,
        boolean verifyStatus
    ) {
        if (isBlank(accessToken)) {
            throw new AdminInvalidAccessTokenException(accessToken);
        }
        long adminId = accessTokenService.extractAdminId(accessToken);
        if (adminId <= ZERO_LONG) {
            throw new AdminInvalidAccessTokenException(accessToken);
        }
        AdminAccessToken entity = getAccessTokenEntityByAccessToken(
            accessToken
        );
        if (entity == null) {
            throw new AdminInvalidAccessTokenException(accessToken);
        }
        String tokenType = entity.getTokenType();
        if (!tokenTypes.isEmpty()
            && isBlank(tokenType)
            || !tokenTypes.contains(tokenType)
        ) {
            throw new AdminInvalidAccessTokenException(accessToken);
        }
        if (adminId != entity.getAdminId()) {
            throw new AdminInvalidAccessTokenException(accessToken);
        }
        String status = entity.getStatus();
        if (verifyStatus
            && !AccessTokenStatus.ACTIVATED.equalsValue(status)
            && !AccessTokenStatus.ACTIVATED_2FA.equalsValue(status)
        ) {
            if (AccessTokenStatus.WAITING_2FA.equalsValue(status)) {
                throw new AdminWaiting2FaAccessTokenException(
                    accessToken
                );
            }
            throw new AdminInvalidAccessTokenException(accessToken);
        }
        LocalDateTime now = clock.nowDateTime();
        if (now.isAfter(entity.getExpiredAt())) {
            throw new AdminAccessTokenExpiredException(accessToken);
        }
        return entity;
    }
}
