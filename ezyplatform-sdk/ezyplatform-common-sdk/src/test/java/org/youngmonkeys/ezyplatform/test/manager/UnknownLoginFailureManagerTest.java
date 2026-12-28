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

package org.youngmonkeys.ezyplatform.test.manager;

import com.tvd12.test.assertion.Asserts;
import lombok.AllArgsConstructor;
import org.testng.annotations.Test;
import org.youngmonkeys.ezyplatform.manager.UnknownLoginFailureManager;
import org.youngmonkeys.ezyplatform.model.LoginFailuresModel;

import java.util.Arrays;

public class UnknownLoginFailureManagerTest {

    @Test
    public void blockAfterMaxFailuresTest() {
        TestUnknownLoginFailureManager instance =
            new TestUnknownLoginFailureManager(2, 1000);

        LoginFailuresModel first = instance.increaseLoginFailures("ghost");
        Asserts.assertEquals(first.getLoginFailures(), 1);
        Asserts.assertEquals(first.getBlockDuration(), 0);
        Asserts.assertEquals(instance.getBlockDurationInMinutes("ghost"), 0);

        LoginFailuresModel second = instance.increaseLoginFailures(" GHOST ");
        Asserts.assertEquals(second.getLoginFailures(), 2);
        Asserts.assertEquals(second.getBlockDuration(), 5);
        Asserts.assertEquals(instance.getBlockDurationInMinutes("ghost"), 5);
        Asserts.assertEquals(instance.getBlockDurationInMinutes("other"), 0);
    }

    @Test
    public void disabledTest() {
        TestUnknownLoginFailureManager instance =
            new TestUnknownLoginFailureManager(0, 1000);
        for (int i = 0; i < 20; ++i) {
            instance.increaseLoginFailures("ghost");
        }
        Asserts.assertEquals(instance.getBlockDurationInMinutes("ghost"), 0);
    }

    @Test
    public void removeLeastRecentlyUsedWhenFullTest() {
        TestUnknownLoginFailureManager instance =
            new TestUnknownLoginFailureManager(1, 1000);
        instance.increaseLoginFailures("eldest");
        instance.increaseLoginFailures("recent");
        for (int i = 0; i < 998; ++i) {
            instance.increaseLoginFailures("ghost" + i);
        }
        Asserts.assertEquals(instance.getBlockDurationInMinutes("eldest"), 5);
        Asserts.assertEquals(instance.getBlockDurationInMinutes("recent"), 5);

        instance.increaseLoginFailures("new");

        Asserts.assertEquals(instance.getBlockDurationInMinutes("ghost0"), 0);
        Asserts.assertEquals(instance.getBlockDurationInMinutes("ghost1"), 5);
        Asserts.assertEquals(instance.getBlockDurationInMinutes("eldest"), 5);
        Asserts.assertEquals(instance.getBlockDurationInMinutes("recent"), 5);
        Asserts.assertEquals(instance.getBlockDurationInMinutes("new"), 5);
    }

    @Test
    public void shrinkWhenMaxSizeReducedTest() {
        TestUnknownLoginFailureManager instance =
            new TestUnknownLoginFailureManager(1, 5);
        for (int i = 0; i < 5; ++i) {
            instance.increaseLoginFailures("ghost" + i);
        }

        instance.maxUnknownLoginUsernames = 2;
        instance.increaseLoginFailures("new");

        for (int i = 0; i < 4; ++i) {
            Asserts.assertEquals(
                instance.getBlockDurationInMinutes("ghost" + i),
                0
            );
        }
        Asserts.assertEquals(instance.getBlockDurationInMinutes("ghost4"), 5);
        Asserts.assertEquals(instance.getBlockDurationInMinutes("new"), 5);
    }

    @Test
    public void failureWhileBlockedDoesNotExtendBlockTest() {
        TestUnknownLoginFailureManager instance =
            new TestUnknownLoginFailureManager(2, 1000);
        instance.increaseLoginFailures("ghost");
        instance.increaseLoginFailures("ghost");

        LoginFailuresModel actual = instance.increaseLoginFailures("ghost");

        Asserts.assertEquals(actual.getLoginFailures(), 2);
        Asserts.assertEquals(actual.getMaxLoginFailures(), 2);
        Asserts.assertEquals(actual.getBlockDuration(), 0);
        Asserts.assertEquals(instance.getBlockDurationInMinutes("ghost"), 5);
    }

    @Test
    public void nullAndTooLongUsernameTest() {
        TestUnknownLoginFailureManager instance =
            new TestUnknownLoginFailureManager(1, 1000);
        char[] chars = new char[128];
        Arrays.fill(chars, 'a');
        String longUsername = new String(chars);

        instance.increaseLoginFailures(null);
        instance.increaseLoginFailures(longUsername + "b");

        Asserts.assertEquals(instance.getBlockDurationInMinutes(null), 5);
        Asserts.assertEquals(
            instance.getBlockDurationInMinutes(longUsername + "c"),
            5
        );
    }

    @AllArgsConstructor
    private static class TestUnknownLoginFailureManager
        extends UnknownLoginFailureManager {

        private int maxLoginFailures;
        private int maxUnknownLoginUsernames;

        @Override
        protected int getMaxLoginFailures() {
            return maxLoginFailures;
        }

        @Override
        protected int getLoginFailureBlockDuration() {
            return 5;
        }

        @Override
        protected int getMaxUnknownLoginUsernames() {
            return maxUnknownLoginUsernames;
        }
    }
}
