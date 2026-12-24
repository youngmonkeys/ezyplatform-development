/*
 * Copyright 2025 youngmonkeys.org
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

import org.mozilla.javascript.Context;
import org.mozilla.javascript.Scriptable;
import org.mozilla.javascript.Undefined;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

import static org.youngmonkeys.ezyplatform.constant.CommonConstants.*;
import static org.youngmonkeys.ezyplatform.util.Strings.toBigDecimalOrNull;

public final class JavascriptExecutors {

    private JavascriptExecutors() {}

    /**
     * Executes the given JavaScript script with the provided parameters.
     *
     * <p>The script is evaluated as executable code. If user-controlled input is
     * passed as the script, an attacker can execute arbitrary code in the
     * JavaScript runtime. Only execute trusted, server-controlled scripts. Do not
     * allow end users to submit code that is passed to this method.</p>
     */
    public static Object execute(
        String script,
        Map<String, Object> parameters
    ) {
        try (Context context = JavascriptContextFactory
            .getInstance()
            .enterContext()
        ) {
            Scriptable scope = context.initSafeStandardObjects();
            JavascriptParameters.putPureParameters(
                context,
                scope,
                parameters
            );
            return context.evaluateString(
                scope,
                script,
                NULL_STRING,
                ZERO,
                NULL_STRING
            );
        }
    }

    /**
     * Executes the given JavaScript script and converts the result to
     * {@link BigDecimal}.
     *
     * <p>The script is evaluated as executable code. If user-controlled input is
     * passed as the script, an attacker can execute arbitrary code in the
     * JavaScript runtime. Only execute trusted, server-controlled scripts. Do not
     * allow end users to submit code that is passed to this method.</p>
     */
    public static BigDecimal execute(
        String script,
        Map<String, Object> parameters,
        int bigDecimalScale,
        RoundingMode roundingMode
    ) {
        Object result = execute(script, parameters);
        if (result == null || result instanceof Undefined) {
            return NULL_BIG_DECIMAL;
        }
        String resultStr = result.toString();
        BigDecimal resultBigDecimal = toBigDecimalOrNull(
            resultStr
        );
        if (resultBigDecimal == null) {
            return NULL_BIG_DECIMAL;
        }
        return resultBigDecimal.setScale(
            bigDecimalScale,
            roundingMode
        );
    }
}
