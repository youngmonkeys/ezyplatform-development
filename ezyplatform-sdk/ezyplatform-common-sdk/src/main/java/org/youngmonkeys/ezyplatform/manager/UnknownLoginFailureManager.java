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

package org.youngmonkeys.ezyplatform.manager;

import org.youngmonkeys.ezyplatform.model.LoginFailuresModel;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import static org.youngmonkeys.ezyplatform.constant.CommonConstants.ZERO;

public abstract class UnknownLoginFailureManager {

    private final Map<String, LoginFailure> failureByUsername =
        new LinkedHashMap<>(16, 0.75F, true);
    private long lastCleanedAt;

    private static final int MAX_USERNAME_LENGTH = 128;
    private static final long ONE_MINUTE = 60 * 1000L;

    public synchronized int getBlockDurationInMinutes(
        String username
    ) {
        LoginFailure failure = failureByUsername
            .get(toKey(username));
        if (failure == null) {
            return ZERO;
        }
        return toMinutes(
            failure.blockedUntil - System.currentTimeMillis()
        );
    }

    public LoginFailuresModel increaseLoginFailures(
        String username
    ) {
        int maxLoginFailures = getMaxLoginFailures();
        if (maxLoginFailures <= ZERO) {
            return LoginFailuresModel.builder().build();
        }
        return increaseLoginFailures(
            username,
            maxLoginFailures,
            getLoginFailureBlockDuration(),
            getMaxUnknownLoginUsernames()
        );
    }

    private synchronized LoginFailuresModel increaseLoginFailures(
        String username,
        int maxLoginFailures,
        int blockDurationInMinutes,
        int maxSize
    ) {
        long now = System.currentTimeMillis();
        removeExpiredFailures(now);
        LoginFailure failure = getOrCreateFailure(
            toKey(username),
            maxSize
        );
        int blockDuration = 0;
        if (now > failure.blockedUntil) {
            failure.count = failure.count >= maxLoginFailures
                ? 1
                : failure.count + 1;
            if (failure.count >= maxLoginFailures) {
                blockDuration = blockDurationInMinutes;
                failure.blockedUntil = now + blockDuration * ONE_MINUTE;
            }
        }
        return LoginFailuresModel.builder()
            .loginFailures(failure.count)
            .blockDuration(blockDuration)
            .maxLoginFailures(maxLoginFailures)
            .build();
    }

    protected abstract int getMaxLoginFailures();

    protected abstract int getLoginFailureBlockDuration();

    protected abstract int getMaxUnknownLoginUsernames();

    private void removeExpiredFailures(long now) {
        if (now - lastCleanedAt < ONE_MINUTE) {
            return;
        }
        lastCleanedAt = now;
        failureByUsername.values().removeIf(it ->
            it.blockedUntil > 0 && now > it.blockedUntil
        );
    }

    private LoginFailure getOrCreateFailure(
        String key,
        int maxSize
    ) {
        LoginFailure failure = failureByUsername.get(key);
        if (failure == null) {
            removeEldestFailures(maxSize - 1);
            failure = new LoginFailure();
            failureByUsername.put(key, failure);
        }
        return failure;
    }

    private void removeEldestFailures(
        int remainingSize
    ) {
        Iterator<String> iterator =
            failureByUsername.keySet().iterator();
        while (failureByUsername.size() > remainingSize
            && iterator.hasNext()
        ) {
            iterator.next();
            iterator.remove();
        }
    }

    private String toKey(String username) {
        String key = String.valueOf(username)
            .trim()
            .toLowerCase(Locale.ROOT);
        return key.length() > MAX_USERNAME_LENGTH
            ? key.substring(0, MAX_USERNAME_LENGTH)
            : key;
    }

    private int toMinutes(long duration) {
        return duration <= ZERO
            ? ZERO
            : (int) ((duration + ONE_MINUTE - 1) / ONE_MINUTE);
    }

    private static class LoginFailure {
        private int count;
        private long blockedUntil;
    }
}
