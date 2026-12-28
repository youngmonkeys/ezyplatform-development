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

package org.youngmonkeys.ezyplatform.util;

import java.net.URLDecoder;
import java.util.Locale;
import java.util.regex.Pattern;

public final class QueryStrings {

    private static final String MASK = "***";
    private static final Pattern PATTERN_SENSITIVE_NAME = Pattern.compile(
        "token|password|passwd|pwd|secret|signature|ticket|credential"
            + "|authorization|cookie|otp|^code$|^key$|api[_-]?key|private[_-]?key"
            + "|share[_-]?key"
    );
    private static final Pattern PATTERN_SENSITIVE_VALUE = Pattern.compile(
        "(token|password|secret|ticket|key|code)="
    );

    private QueryStrings() {}

    public static String maskSensitiveParameters(String queryString) {
        if (queryString == null || queryString.isEmpty()) {
            return queryString;
        }
        String[] parameters = queryString.split("&", -1);
        for (int i = 0; i < parameters.length; ++i) {
            parameters[i] = maskIfSensitive(parameters[i]);
        }
        return String.join("&", parameters);
    }

    private static String maskIfSensitive(String parameter) {
        int index = parameter.indexOf('=');
        if (index < 0) {
            return parameter;
        }
        String name = decode(parameter.substring(0, index));
        String value = decode(decode(parameter.substring(index + 1)));
        boolean sensitive = PATTERN_SENSITIVE_NAME.matcher(name).find()
            || PATTERN_SENSITIVE_VALUE.matcher(value).find();
        return sensitive
            ? parameter.substring(0, index + 1) + MASK
            : parameter;
    }

    private static String decode(String value) {
        String decodedValue;
        try {
            decodedValue = URLDecoder.decode(value, "UTF-8");
        } catch (Exception e) {
            decodedValue = value;
        }
        return decodedValue.toLowerCase(Locale.ROOT);
    }
}
