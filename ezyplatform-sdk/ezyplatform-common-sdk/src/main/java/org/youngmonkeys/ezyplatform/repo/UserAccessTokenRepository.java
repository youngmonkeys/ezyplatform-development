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

package org.youngmonkeys.ezyplatform.repo;

import com.tvd12.ezydata.database.EzyDatabaseRepository;
import com.tvd12.ezydata.database.annotation.EzyQuery;
import org.youngmonkeys.ezyplatform.entity.UserAccessToken;

import java.util.Collection;
import java.util.List;

public interface UserAccessTokenRepository
    extends EzyDatabaseRepository<Long, UserAccessToken> {

    @Deprecated
    void deleteByToken(
        String accessToken
    );

    void deleteByTokenIn(
        Collection<String> tokens
    );

    void deleteByTokenInAndUserId(
        Collection<String> tokens,
        long userId
    );

    void deleteByTokenAndUserId(
        String accessToken,
        long userId
    );

    void deleteByUserId(
        long userId
    );

    void deleteByUserIdIn(
        Collection<Long> userIds
    );

    UserAccessToken findByUserIdAndTokenType(
        long userId,
        String tokenType
    );

    @Deprecated
    UserAccessToken findByToken(
        String accessToken
    );

    List<UserAccessToken> findByTokenIn(
        Collection<String> tokens
    );

    @EzyQuery(
        "SELECT e FROM UserAccessToken e " +
            "WHERE e.userId = ?0 " +
            "AND e.tokenType = ?1 " +
            "ORDER BY e.id DESC"
    )
    UserAccessToken findLatestByUserIdAndTokenType(
        long userId,
        String tokenType
    );
}
