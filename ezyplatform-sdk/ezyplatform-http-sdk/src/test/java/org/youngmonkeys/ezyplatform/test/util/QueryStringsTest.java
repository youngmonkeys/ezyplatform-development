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

package org.youngmonkeys.ezyplatform.test.util;

import com.tvd12.test.assertion.Asserts;
import org.testng.annotations.Test;

import static org.youngmonkeys.ezyplatform.util.QueryStrings.maskSensitiveParameters;

public class QueryStringsTest {

    @Test
    public void emptyTest() {
        Asserts.assertNull(maskSensitiveParameters(null));
        Asserts.assertEquals(maskSensitiveParameters(""), "");
    }

    @Test
    public void normalParametersAreKeptTest() {
        String queryString = "lang=vi&keyword=a%20b&limit=30&debug";
        Asserts.assertEquals(maskSensitiveParameters(queryString), queryString);
    }

    @Test
    public void sensitiveParametersTest() {
        Asserts.assertEquals(
            maskSensitiveParameters(
                "adminAccessToken=abc&lang=vi&token=x&PASSWORD=y&code=z&api_key=k"
            ),
            "adminAccessToken=***&lang=vi&token=***&PASSWORD=***&code=***&api_key=***"
        );
    }

    @Test
    public void encodedNameTest() {
        Asserts.assertEquals(
            maskSensitiveParameters("access%54oken=abc"),
            "access%54oken=***"
        );
    }

    @Test
    public void nestedUrlTest() {
        Asserts.assertEquals(
            maskSensitiveParameters("callbackUri=%2Fa%3Ftoken%3Dabc&lang=en"),
            "callbackUri=***&lang=en"
        );
    }
}
