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
import org.testng.annotations.Test;
import org.youngmonkeys.ezyplatform.manager.UnknownLoginFailureManager;
import org.youngmonkeys.ezyplatform.model.LoginFailuresModel;

public class UnknownLoginFailureManagerTest {

    @Test
    public void blockAfterMaxFailuresTest() {
        UnknownLoginFailureManager instance = new UnknownLoginFailureManager();

        LoginFailuresModel first = instance.increaseLoginFailures("ghost", 2, 5);
        Asserts.assertEquals(first.getLoginFailures(), 1);
        Asserts.assertEquals(first.getBlockDuration(), 0);
        Asserts.assertEquals(instance.getBlockDurationInMinutes("ghost"), 0);

        LoginFailuresModel second = instance.increaseLoginFailures(" GHOST ", 2, 5);
        Asserts.assertEquals(second.getLoginFailures(), 2);
        Asserts.assertEquals(second.getBlockDuration(), 5);
        Asserts.assertEquals(instance.getBlockDurationInMinutes("ghost"), 5);
        Asserts.assertEquals(instance.getBlockDurationInMinutes("other"), 0);
    }

    @Test
    public void disabledTest() {
        UnknownLoginFailureManager instance = new UnknownLoginFailureManager();
        for (int i = 0; i < 20; ++i) {
            instance.increaseLoginFailures("ghost", 0, 5);
        }
        Asserts.assertEquals(instance.getBlockDurationInMinutes("ghost"), 0);
    }
}
