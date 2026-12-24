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

package org.youngmonkeys.ezyplatform.test.util;

import com.tvd12.ezyfox.util.EzyMapBuilder;
import com.tvd12.test.assertion.Asserts;
import org.mozilla.javascript.RhinoException;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;
import org.youngmonkeys.ezyplatform.exception.JavascriptExecutionTimeoutException;
import org.youngmonkeys.ezyplatform.util.JavascriptContextFactory;
import org.youngmonkeys.ezyplatform.util.JavascriptExecutors;
import org.youngmonkeys.ezyplatform.util.JavascriptParameters;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class JavascriptExecutorsTest {

    @Test
    public void executeTest() {
        // given
        String script = "foo + bar";
        Map<String, Object> parameters = EzyMapBuilder
            .mapBuilder()
            .put("foo", new BigDecimal("10.2"))
            .put("bar", new BigDecimal("10.3"))
            .toMap();

        // when
        BigDecimal result1 = JavascriptExecutors
            .execute(
                script,
                parameters,
                2,
                RoundingMode.UP
            );
        BigDecimal result2 = JavascriptExecutors
            .execute(
                script,
                parameters,
                0,
                RoundingMode.UP
            );

        // then
        Asserts.assertEquals(result1, new BigDecimal("20.50"));
        Asserts.assertEquals(result2, new BigDecimal("21"));
    }

    @Test
    public void executeReturnTest() {
        // given
        String script = "if (foo < 10) { 20; } else { bar; }";
        Map<String, Object> parameters = EzyMapBuilder
            .mapBuilder()
            .put("foo", new BigDecimal("10.2"))
            .put("bar", new BigDecimal("10.3"))
            .toMap();

        // when
        BigDecimal result1 = JavascriptExecutors
            .execute(
                script,
                parameters,
                2,
                RoundingMode.UP
            );
        BigDecimal result2 = JavascriptExecutors
            .execute(
                script,
                parameters,
                0,
                RoundingMode.UP
            );

        // then
        Asserts.assertEquals(result1, new BigDecimal("10.30"));
        Asserts.assertEquals(result2, new BigDecimal("11"));
    }

    @Test
    public void executeReturnNothingTest() {
        // given
        String script = "";

        // when
        BigDecimal result = JavascriptExecutors
            .execute(
                script,
                Collections.emptyMap(),
                2,
                RoundingMode.UP
            );

        // then
        Asserts.assertNull(result);
    }

    @Test
    public void executeReturnNullTest() {
        // given
        String script = "null";

        // when
        BigDecimal result = JavascriptExecutors
            .execute(
                script,
                Collections.emptyMap(),
                2,
                RoundingMode.UP
            );

        // then
        Asserts.assertNull(result);
    }

    @Test
    public void executeReturnNullValueTest() {
        // given
        String script = ";";

        // when
        BigDecimal result = JavascriptExecutors
            .execute(
                script,
                Collections.emptyMap(),
                2,
                RoundingMode.UP
            );

        // then
        Asserts.assertNull(result);
    }

    @Test
    public void executeReturnNullFuncTest() {
        // given
        String script = "function a() {return null;} a();";

        // when
        BigDecimal result = JavascriptExecutors
            .execute(
                script,
                Collections.emptyMap(),
                2,
                RoundingMode.UP
            );

        // then
        Asserts.assertNull(result);
    }

    @Test
    public void executeReturnNullStrTest() {
        // given
        String script = "'null'";

        // when
        BigDecimal result = JavascriptExecutors
            .execute(
                script,
                Collections.emptyMap(),
                2,
                RoundingMode.UP
            );

        // then
        Asserts.assertNull(result);
    }

    @Test
    public void executeReturnFormulaStrTest() {
        // given
        String script =
            "if (price > 20000) { \n" +
            "    0.1; \n" +
            "} else if (price == 20000) { \n" +
            "    0.09; \n" +
            "} else if (price == 19000) { \n" +
            "    0.08; \n" +
            "} else if (price == 18000) {\n" +
            "    0.07; \n" +
            "} else if (price == 17000) {\n" +
            "    0.06; \n" +
            "} else {\n" +
            "    0.05;\n" +
            "}";

        // when
        BigDecimal result = JavascriptExecutors
            .execute(
                script,
                EzyMapBuilder.mapBuilder()
                    .put("price", 18000)
                    .toMap(),
                2,
                RoundingMode.UP
            );

        // then
        Asserts.assertEquals(result, new BigDecimal("0.07"));
    }

    @DataProvider
    public Object[][] dangerousScripts() {
        return new Object[][]{
            {"java.lang.Runtime.getRuntime()"},
            {"Packages.java.lang.Runtime.getRuntime()"},
            {"new java.util.ArrayList()"},
            {"foo.getClass()"}
        };
    }

    @Test(
        dataProvider = "dangerousScripts",
        expectedExceptions = RhinoException.class
    )
    public void executeDangerousScriptTest(String script) {
        // given
        Map<String, Object> parameters = Collections.singletonMap(
            "foo",
            new BigDecimal("10.2")
        );

        // when
        // then
        JavascriptExecutors.execute(script, parameters);
    }

    @Test
    public void executeWithMaxDepthParameterTest() {
        // given
        Object value = nestedList(JavascriptParameters.MAX_DEPTH);

        // when
        Object actual = JavascriptExecutors.execute(
            "foo.length",
            Collections.singletonMap("foo", value)
        );

        // then
        Asserts.assertEquals(((Number) actual).intValue(), 1);
    }

    @Test
    public void executeWithTooDeepParameterTest() {
        // given
        Object value = nestedList(JavascriptParameters.MAX_DEPTH + 1);

        // when
        // then
        assertParameterRejected(value, "is nested deeper than");
    }

    @Test
    public void executeWithSelfReferenceParameterTest() {
        // given
        Map<String, Object> map = new HashMap<>();
        map.put("self", map);
        List<Object> list = new ArrayList<>();
        list.add(list);

        // when
        // then
        assertParameterRejected(map, "is nested deeper than");
        assertParameterRejected(list, "is nested deeper than");
    }

    @Test
    public void executeWithTooManyElementsParameterTest() {
        // given
        int size = JavascriptParameters.MAX_ELEMENTS + 1;

        // when
        // then
        assertParameterRejected(new int[size], "exceeds max elements");
        assertParameterRejected(
            Collections.nCopies(size, 1),
            "exceeds max elements"
        );
    }

    @Test
    public void executeWithSharedReferenceParameterTest() {
        // given
        Object value = 1;
        for (int i = 0; i < JavascriptParameters.MAX_DEPTH; ++i) {
            value = Arrays.asList(value, value);
        }

        // when
        // then
        assertParameterRejected(value, "exceeds max elements");
    }

    @DataProvider
    public Object[][] infiniteScripts() {
        return new Object[][]{
            {"while (true) {}"},
            {"for (;;) { foo = foo + 1; }"},
            {"try { while (true) {} } catch (e) {} 1"},
            {"try { while (true) {} } finally { 1 }"},
            {"while (true) { try { while (true) {} } catch (e) {} }"},
            {"function f() { while (true) {} } f()"},
            {"[1, 2].forEach(function () { while (true) {} })"},
            {"eval('while (true) {}')"}
        };
    }

    @Test(dataProvider = "infiniteScripts")
    public void executeInfiniteScriptTest(String script) {
        // given
        JavascriptContextFactory factory = JavascriptContextFactory
            .getInstance();
        long maxExecutionTime = factory.getMaxExecutionTime();
        factory.setMaxExecutionTime(200L);
        Map<String, Object> parameters = Collections.singletonMap(
            "foo",
            1
        );

        try {
            // when
            long startTime = System.currentTimeMillis();
            Throwable e = Asserts.assertThrows(() ->
                JavascriptExecutors.execute(script, parameters)
            );
            long elapsedTime = System.currentTimeMillis() - startTime;

            // then
            Asserts.assertEqualsType(
                e,
                JavascriptExecutionTimeoutException.class
            );
            Asserts.assertTrue(elapsedTime < 5000L);
            Object actual = JavascriptExecutors.execute(
                "foo + 1",
                parameters
            );
            Asserts.assertEquals(((Number) actual).intValue(), 2);
        } finally {
            factory.setMaxExecutionTime(maxExecutionTime);
        }
    }

    @Test
    public void executeLongScriptUnderMaxExecutionTimeTest() {
        // given
        String script = "" +
            "var sum = 0;" +
            "for (var i = 0; i < 100000; ++i) { sum += i; }" +
            "sum";

        // when
        Object actual = JavascriptExecutors.execute(
            script,
            Collections.emptyMap()
        );

        // then
        Asserts.assertEquals(((Number) actual).longValue(), 4999950000L);
    }

    @Test
    public void setInvalidMaxExecutionTimeTest() {
        // given
        JavascriptContextFactory factory = JavascriptContextFactory
            .getInstance();

        // when
        Throwable e = Asserts.assertThrows(() ->
            factory.setMaxExecutionTime(0L)
        );

        // then
        Asserts.assertEqualsType(e, IllegalArgumentException.class);
        Asserts.assertEquals(
            factory.getMaxExecutionTime(),
            JavascriptContextFactory.DEFAULT_MAX_EXECUTION_TIME
        );
    }

    private Object nestedList(int depth) {
        Object value = 1;
        for (int i = 0; i < depth; ++i) {
            value = Collections.singletonList(value);
        }
        return value;
    }

    private void assertParameterRejected(
        Object value,
        String expectedMessage
    ) {
        Throwable e = Asserts.assertThrows(() ->
            JavascriptExecutors.execute(
                "1",
                Collections.singletonMap("foo", value)
            )
        );
        Asserts.assertEqualsType(e, IllegalArgumentException.class);
        Asserts.assertTrue(e.getMessage().contains(expectedMessage));
    }
}
