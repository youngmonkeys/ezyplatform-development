/*
 * Copyright 2026 youngmonkeys.org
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

package org.youngmonkeys.ezyplatform.test.service;

import com.tvd12.ezyfox.bean.EzyBeanContext;
import com.tvd12.ezyfox.bean.impl.EzySimpleSingletonFactory;
import com.tvd12.test.assertion.Asserts;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.RhinoException;
import org.mozilla.javascript.Scriptable;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;
import org.youngmonkeys.ezyplatform.exception.JavascriptExecutionTimeoutException;
import org.youngmonkeys.ezyplatform.service.JavascriptService;
import org.youngmonkeys.ezyplatform.util.JavascriptContextFactory;
import org.youngmonkeys.ezyplatform.util.JavascriptParameters;

import java.io.File;
import java.math.BigDecimal;
import java.util.*;

import static org.mockito.Mockito.*;
import static org.youngmonkeys.ezyplatform.constant.CommonConstants.NULL_STRING;
import static org.youngmonkeys.ezyplatform.service.JavascriptService.ObjectResultJavascriptFunction;

public class JavascriptServiceTest {

    private EzyBeanContext beanContext;
    private EzySimpleSingletonFactory singletonFactory;

    @BeforeMethod
    public void setup() {
        this.beanContext = mock(EzyBeanContext.class);
        this.singletonFactory = new EzySimpleSingletonFactory();
        when(beanContext.getSingletonFactory())
            .thenReturn(singletonFactory);
    }

    @Test
    public void constructorTest() {
        // when
        new JavascriptService(beanContext);

        // then
        verifyZeroInteractions(beanContext);
    }

    @Test
    public void unsafeExecuteWithAllowedBeanTest() {
        // given
        JavascriptService instance = new JavascriptService(
            beanContext
        );
        singletonFactory.addSingleton("greetingBean", new GreetingBean());
        Map<String, Object> parameters = new HashMap<>();
        parameters.put("name", "Codex");
        parameters.put("value", 7);

        // when
        Object actual = instance.unsafeExecute(
            "" +
                "var greeter = getBean('greetingBean');" +
                "greeter.greet(name) + '-' + (value + 1)",
            parameters,
            Collections.singletonList("greetingBean")
        );

        // then
        Asserts.assertEquals(actual, "Hello Codex-8");
    }

    @Test
    public void unsafeExecuteWithJavascriptFunctionTest() {
        // given
        JavascriptService instance = new JavascriptService(
            beanContext
        );
        singletonFactory.addSingleton("greetingBean", new GreetingBean());
        Map<String, Object> parameters = new HashMap<>();
        parameters.put("name", "Platform");
        parameters.put("number", 5);

        // when
        Object actual = instance.unsafeExecute(
            parameters,
            (context, scope) -> ((Context) context).evaluateString(
                (Scriptable) scope,
                "" +
                    "var greeter = getBean('greetingBean');" +
                    "greeter.greet(name) + '-' + (number * 2)",
                "JavascriptServiceTest",
                1,
                null
            ).toString(),
            Collections.singletonList("greetingBean")
        );

        // then
        Asserts.assertEquals(actual, "Hello Platform-10");
    }

    @Test
    public void unsafeExecuteWithMultipleAllowedBeansTest() {
        // given
        JavascriptService instance = new JavascriptService(
            beanContext
        );
        Map<String, Object> parameters = new HashMap<>();
        parameters.put("name", "Codex");
        parameters.put("a", 2);
        parameters.put("b", 3);
        singletonFactory.addSingleton("greetingBean", new GreetingBean());
        singletonFactory.addSingleton("sumBean", new SumBean());

        // when
        Object actual = instance.unsafeExecute(
            "" +
                "var greeter = getBean('greetingBean');" +
                "var calculator = getBean('sumBean');" +
                "greeter.greet(name) + '-' + calculator.sum(a, b)",
            parameters,
            Arrays.asList("greetingBean", "sumBean")
        );

        // then
        Asserts.assertEquals(actual, "Hello Codex-5");
    }

    @Test
    public void executeUndefinedResultTest() {
        // given
        JavascriptService instance = new JavascriptService(
            beanContext
        );

        // when
        Object actual = instance.execute(
            "var answer = 1 + 1;",
            Collections.emptyMap()
        );

        // then
        Asserts.assertEquals(actual, NULL_STRING);
    }

    @Test
    public void executeNullResultTest() {
        // given
        JavascriptService instance = new JavascriptService(
            beanContext
        );

        // when
        Object actual = instance.execute(
            "null",
            Collections.emptyMap()
        );

        // then
        Asserts.assertEquals(actual, NULL_STRING);
    }

    @Test
    public void unsafeExecuteWithObjectResultJavascriptFunctionTest() {
        // given
        JavascriptService instance = new JavascriptService(
            beanContext
        );
        singletonFactory.addSingleton("characterBean", new CharacterBean());
        Map<String, Object> parameters = new HashMap<>();
        parameters.put("name", "EzyPlatform");
        parameters.put("enabled", true);

        // when
        Object actual = instance.unsafeExecute(
            parameters,
            new ObjectResultJavascriptFunction(
                "" +
                    "var characters = getBean('characterBean');" +
                    "({" +
                    "mapValue: {id: 1, name: name}," +
                    "listValue: ['admin', 'web']," +
                    "stringValue: name," +
                    "numberValue: 21 * 2," +
                    "booleanValue: enabled," +
                    "characterValue: characters.first(name)" +
                "})"
            ),
            Collections.singletonList("characterBean")
        );

        // then
        Asserts.assertTrue(actual instanceof Map);
        Map<?, ?> map = (Map<?, ?>) actual;
        Map<?, ?> mapValue = (Map<?, ?>) map.get("mapValue");
        Asserts.assertEquals(
            ((Number) mapValue.get("id")).intValue(),
            1
        );
        Asserts.assertEquals(
            mapValue.get("name"),
            "EzyPlatform"
        );
        List<?> listValue = (List<?>) map.get("listValue");
        Asserts.assertEquals(listValue.size(), 2);
        Asserts.assertEquals(listValue.get(0), "admin");
        Asserts.assertEquals(listValue.get(1), "web");
        Asserts.assertEquals(
            map.get("stringValue"),
            "EzyPlatform"
        );
        Asserts.assertEquals(
            ((Number) map.get("numberValue")).intValue(),
            42
        );
        Asserts.assertEquals(
            map.get("booleanValue"),
            Boolean.TRUE
        );
        Asserts.assertEquals(
            map.get("characterValue"),
            Character.valueOf('E')
        );
    }

    @Test
    public void executeObjectResultJavascriptFunctionWithMapTest() {
        // given
        JavascriptService instance = new JavascriptService(
            beanContext
        );

        // when
        Object actual = instance.execute(
            Collections.emptyMap(),
            new ObjectResultJavascriptFunction(
                "({" +
                    "id: 1," +
                    "name: 'EzyPlatform'," +
                    "active: true," +
                    "tags: ['admin', 'web']," +
                    "owner: {name: 'youngmonkeys'}" +
                "})"
            )
        );

        // then
        Asserts.assertTrue(actual instanceof Map);
        Map<?, ?> map = (Map<?, ?>) actual;
        Asserts.assertEquals(
            ((Number) map.get("id")).intValue(),
            1
        );
        Asserts.assertEquals(map.get("name"), "EzyPlatform");
        Asserts.assertEquals(map.get("active"), Boolean.TRUE);
        List<?> tags = (List<?>) map.get("tags");
        Asserts.assertEquals(tags.size(), 2);
        Asserts.assertEquals(tags.get(0), "admin");
        Asserts.assertEquals(tags.get(1), "web");
        Asserts.assertEquals(
            ((Map<?, ?>) map.get("owner")).get("name"),
            "youngmonkeys"
        );
    }

    @Test
    public void executeObjectResultJavascriptFunctionWithListTest() {
        // given
        JavascriptService instance = new JavascriptService(
            beanContext
        );

        // when
        Object actual = instance.execute(
            Collections.emptyMap(),
            new ObjectResultJavascriptFunction(
                "[" +
                    "{code: 'media', enabled: true}," +
                    "{code: 'delivery', values: [1, 2, 3]}" +
                "]"
            )
        );

        // then
        Asserts.assertTrue(actual instanceof List);
        List<?> list = (List<?>) actual;
        Asserts.assertEquals(list.size(), 2);
        Asserts.assertEquals(
            ((Map<?, ?>) list.get(0)).get("code"),
            "media"
        );
        Asserts.assertEquals(
            ((Map<?, ?>) list.get(0)).get("enabled"),
            Boolean.TRUE
        );
        List<?> values = (List<?>) ((Map<?, ?>) list.get(1))
            .get("values");
        Asserts.assertEquals(
            ((Number) values.get(2)).intValue(),
            3
        );
    }

    @Test
    public void executeObjectResultJavascriptFunctionWithStringTest() {
        // given
        JavascriptService instance = new JavascriptService(
            beanContext
        );

        // when
        Object actual = instance.execute(
            Collections.emptyMap(),
            new ObjectResultJavascriptFunction("'EzyPlatform'")
        );

        // then
        Asserts.assertEquals(actual, "EzyPlatform");
    }

    @Test
    public void executeObjectResultJavascriptFunctionWithNumberTest() {
        // given
        JavascriptService instance = new JavascriptService(
            beanContext
        );

        // when
        Object actual = instance.execute(
            Collections.emptyMap(),
            new ObjectResultJavascriptFunction("21 * 2")
        );

        // then
        Asserts.assertTrue(actual instanceof Number);
        Asserts.assertEquals(((Number) actual).intValue(), 42);
    }

    @Test
    public void executeObjectResultJavascriptFunctionWithBooleanTest() {
        // given
        JavascriptService instance = new JavascriptService(
            beanContext
        );

        // when
        Object actual = instance.execute(
            Collections.emptyMap(),
            new ObjectResultJavascriptFunction("1 < 2")
        );

        // then
        Asserts.assertEquals(actual, Boolean.TRUE);
    }

    @Test
    public void unsafeExecuteObjectResultJavascriptFunctionWithCharacterTest() {
        // given
        JavascriptService instance = new JavascriptService(
            beanContext
        );
        singletonFactory.addSingleton("characterBean", new CharacterBean());
        Map<String, Object> parameters = new HashMap<>();
        parameters.put("value", "Codex");

        // when
        Object actual = instance.unsafeExecute(
            parameters,
            new ObjectResultJavascriptFunction(
                "" +
                    "var characters = getBean('characterBean');" +
                    "characters.first(value)"
            ),
            Collections.singletonList("characterBean")
        );

        // then
        Asserts.assertEquals(actual, Character.valueOf('C'));
    }

    @Test
    public void executeWithPureParametersTest() {
        // given
        JavascriptService instance = new JavascriptService(
            beanContext
        );
        Map<String, Object> product = new HashMap<>();
        product.put("name", "Book");
        product.put("price", new BigDecimal("10.5"));
        product.put("description", null);
        product.put("tags", Arrays.asList("a", "b"));
        product.put("1", "one");
        Map<String, Object> parameters = new HashMap<>();
        parameters.put("products", Collections.singletonList(product));
        parameters.put("numbers", new int[] {1, 2, 3});
        parameters.put("code", 'C');

        // when
        Object actual = instance.execute(
            "var product = products[0];" +
                "[" +
                    "products.length," +
                    "product.name," +
                    "product.price * 2," +
                    "product.description === null," +
                    "product.tags.join('+')," +
                    "product['1']," +
                    "numbers.map(function(it) { return it * 2; }).join('+')," +
                    "code," +
                    "Object.keys(product).length" +
                "].join('|')",
            parameters
        );

        // then
        Asserts.assertEquals(actual, "1|Book|21|true|a+b|one|2+4+6|C|5");
    }

    @Test
    public void executeWithAllPureTypesTest() {
        // given
        JavascriptService instance = new JavascriptService(
            beanContext
        );
        Map<String, Object> parameters = new HashMap<>();
        parameters.put("nothing", null);
        parameters.put("flag", true);
        parameters.put("text", new StringBuilder("hello"));
        parameters.put("names", new String[] {"a", null});
        parameters.put("matrix", new int[][] {{1, 2}, {3}});
        parameters.put("ids", new LinkedHashSet<>(Arrays.asList(1L, 2L)));
        parameters.put("emptyMap", Collections.emptyMap());
        parameters.put("emptyList", Collections.emptyList());

        // when
        Object actual = instance.execute(
            "[" +
                "nothing === null," +
                "flag === true," +
                "typeof text + ':' + text," +
                "names.length + ':' + (names[1] === null)," +
                "matrix[0][1] + matrix[1][0]," +
                "ids.join('+')," +
                "Object.keys(emptyMap).length," +
                "emptyList.length" +
                "].join('|')",
            parameters
        );

        // then
        Asserts.assertEquals(
            actual,
            "true|true|string:hello|2:true|5|1+2|0|0"
        );
    }

    @DataProvider
    public Object[][] mapKeys() {
        return new Object[][] {
            {0},
            {1L},
            {-5},
            {"01"},
            {"-0"},
            {""},
            {"a.b"},
            {"__proto__"},
            {"constructor"},
            {999999999},
            {1000000000},
            {Integer.MAX_VALUE},
            {Integer.MAX_VALUE + 1L},
            {9999999999L},
            {Long.MAX_VALUE},
            {null}
        };
    }

    @Test(dataProvider = "mapKeys")
    public void executeWithMapKeyTest(Object key) {
        // given
        JavascriptService instance = new JavascriptService(
            beanContext
        );
        Map<String, Object> parameters = new HashMap<>();
        parameters.put("data", Collections.singletonMap(key, "value"));
        parameters.put("key", String.valueOf(key));

        // when
        Object actual = instance.execute(
            "data[key] + '|' + (Object.keys(data)[0] === key)",
            parameters
        );
        Object data = instance.execute(
            parameters,
            new ObjectResultJavascriptFunction("data")
        );

        // then
        Asserts.assertEquals(actual, "value|true");
        Asserts.assertEquals(
            data,
            Collections.singletonMap(String.valueOf(key), "value"),
            false
        );
    }

    @Test
    public void executeNotChangeInputParametersTest() {
        // given
        JavascriptService instance = new JavascriptService(
            beanContext
        );
        List<Object> list = new ArrayList<>(Arrays.asList(1, 2));
        Map<String, Object> map = new HashMap<>();
        map.put("name", "before");
        Map<String, Object> parameters = new HashMap<>();
        parameters.put("list", list);
        parameters.put("map", map);

        // when
        instance.execute(
            "list.push(3); map.name = 'after'; map.other = 1;",
            parameters
        );

        // then
        Asserts.assertEquals(list, Arrays.asList(1, 2), false);
        Asserts.assertEquals(
            map,
            Collections.singletonMap("name", "before"),
            false
        );
    }

    @Test
    public void executeNotShareScopeBetweenCallsTest() {
        // given
        JavascriptService instance = new JavascriptService(
            beanContext
        );

        // when
        instance.execute(
            "secret = 1; Object.prototype.leaked = 1;",
            Collections.emptyMap()
        );
        Object actual = instance.execute(
            "typeof secret + '|' + typeof ({}).leaked",
            Collections.emptyMap()
        );

        // then
        Asserts.assertEquals(actual, "undefined|undefined");
    }

    @Test
    public void executeWithMaxElementsOfAllParametersTest() {
        // given
        JavascriptService instance = new JavascriptService(
            beanContext
        );
        int half = JavascriptParameters.MAX_ELEMENTS / 2;
        Map<String, Object> parameters = new HashMap<>();
        parameters.put("a", Collections.nCopies(half, 1));
        parameters.put("b", new int[half]);

        // when
        Object actual = instance.execute("a.length + b.length", parameters);
        parameters.put("c", Collections.singletonMap("key", 1));
        Throwable e = Asserts.assertThrows(() ->
            instance.execute("1", parameters)
        );

        // then
        Asserts.assertEquals(
            new BigDecimal(actual.toString()).intValue(),
            JavascriptParameters.MAX_ELEMENTS
        );
        Asserts.assertEqualsType(e, IllegalArgumentException.class);
        Asserts.assertTrue(e.getMessage().contains("exceeds max elements"));
    }

    @DataProvider
    public Object[][] blankScripts() {
        return new Object[][] {
            {null},
            {""},
            {" \n "}
        };
    }

    @Test(dataProvider = "blankScripts")
    public void executeBlankScriptTest(String script) {
        // given
        JavascriptService instance = new JavascriptService(
            beanContext
        );

        // when
        Object actual = instance.execute(script, Collections.emptyMap());
        Object objectResult = instance.execute(
            Collections.emptyMap(),
            new ObjectResultJavascriptFunction(script)
        );

        // then
        Asserts.assertEquals(actual, NULL_STRING);
        Asserts.assertNull(objectResult);
    }

    @Test
    public void executeObjectResultWithEmptyValuesTest() {
        // given
        JavascriptService instance = new JavascriptService(
            beanContext
        );

        // when
        Object nullResult = instance.execute(
            Collections.emptyMap(),
            new ObjectResultJavascriptFunction("null")
        );
        Object undefinedResult = instance.execute(
            Collections.emptyMap(),
            new ObjectResultJavascriptFunction("undefined")
        );
        Object listResult = instance.execute(
            Collections.emptyMap(),
            new ObjectResultJavascriptFunction("['a', , null, undefined]")
        );
        Object mapResult = instance.execute(
            Collections.emptyMap(),
            new ObjectResultJavascriptFunction("({a: null, b: undefined})")
        );

        // then
        Asserts.assertNull(nullResult);
        Asserts.assertNull(undefinedResult);
        Asserts.assertEquals(
            listResult,
            Arrays.asList("a", null, null, null),
            false
        );
        Map<String, Object> expectedMap = new HashMap<>();
        expectedMap.put("a", null);
        expectedMap.put("b", null);
        Asserts.assertEquals(mapResult, expectedMap, false);
    }

    @Test(expectedExceptions = RhinoException.class)
    public void executeInvalidSyntaxTest() {
        // given
        JavascriptService instance = new JavascriptService(
            beanContext
        );

        // when
        // then
        instance.execute("var = ;", Collections.emptyMap());
    }

    @Test
    public void executeWithJavaObjectParameterTest() {
        // given
        JavascriptService instance = new JavascriptService(
            beanContext
        );
        Map<String, Object> parameters = Collections.singletonMap(
            "order",
            Collections.singletonMap(
                "items",
                Collections.singletonList(new GreetingBean())
            )
        );

        // when
        Throwable e = Asserts.assertThrows(() ->
            instance.execute("1", parameters)
        );

        // then
        Asserts.assertEqualsType(e, IllegalArgumentException.class);
        Asserts.assertTrue(e.getMessage().contains("order.items[0]"));
        Asserts.assertTrue(
            e.getMessage().contains(GreetingBean.class.getName())
        );
    }

    @DataProvider
    public Object[][] javaAccessScripts() {
        return new Object[][] {
            {"java.lang.Integer.parseInt('1')"},
            {"java.lang.Runtime.getRuntime()"},
            {"Packages.java.lang.Runtime.getRuntime()"},
            {"new java.lang.ProcessBuilder(['id'])"},
            {"java.lang.System.getenv()"},
            {"new java.io.File('/')"},
            {"new JavaImporter()"},
            {"new JavaAdapter(Packages.java.lang.Runnable, {})"},
            {"beanContext.getBean('greetingBean')"},
            {"properties.get('password')"},
            {"data.getClass()"},
            {"console.getClass()"},
            {"logger.getClass()"},
            {"logger.getLoggerContext()"},
            {"this['Pack' + 'ages'].java.lang.Runtime"},
            {"eval('java.lang.Runtime.getRuntime()')"},
            {"new Function('return java.lang.Runtime.getRuntime()')()"},
            {"(function() {}).constructor('return Packages')()"}
        };
    }

    @Test(
        dataProvider = "javaAccessScripts",
        expectedExceptions = RhinoException.class
    )
    public void executeJavaAccessScriptTest(String script) {
        // given
        JavascriptService instance = new JavascriptService(
            beanContext
        );

        // when
        // then
        instance.execute(
            script,
            Collections.singletonMap("data", new HashMap<>())
        );
    }

    @Test(expectedExceptions = RhinoException.class)
    public void executeGetBeanTest() {
        // given
        JavascriptService instance = new JavascriptService(
            beanContext
        );

        // when
        // then
        instance.execute(
            "getBean('greetingBean')",
            Collections.emptyMap()
        );
    }

    @Test(
        dataProvider = "javaAccessScripts",
        expectedExceptions = RhinoException.class
    )
    public void unsafeExecuteJavaAccessScriptTest(String script) {
        // given
        JavascriptService instance = new JavascriptService(
            beanContext
        );
        singletonFactory.addSingleton("greetingBean", new GreetingBean());

        // when
        // then
        instance.unsafeExecute(
            script,
            Collections.singletonMap("data", new HashMap<>()),
            Collections.singletonList("greetingBean")
        );
    }

    @DataProvider
    public Object[][] blockedBeanScripts() {
        return new Object[][] {
            {"getBean('dangerousBean').getClass()"},
            {"getBean('dangerousBean')['class']"},
            {"getBean('dangerousBean').classLoader()"},
            {"getBean('dangerousBean').runtime()"},
            {"getBean('dangerousBean').file()"}
        };
    }

    @Test(
        dataProvider = "blockedBeanScripts",
        expectedExceptions = RhinoException.class
    )
    public void unsafeExecuteBlockedBeanScriptTest(String script) {
        // given
        JavascriptService instance = new JavascriptService(
            beanContext
        );
        singletonFactory.addSingleton("dangerousBean", new DangerousBean());

        // when
        // then
        instance.unsafeExecute(
            script,
            Collections.emptyMap(),
            Collections.singletonList("dangerousBean")
        );
    }

    @Test
    public void unsafeExecuteWithNotAllowedBeanTest() {
        // given
        JavascriptService instance = new JavascriptService(
            beanContext
        );
        singletonFactory.addSingleton("greetingBean", new GreetingBean());

        // when
        Object actual = instance.unsafeExecute(
            "getBean('sumBean') === null && getBean() === null" +
                " && getBean(null) === null && getBean(undefined) === null",
            Collections.emptyMap(),
            Collections.singletonList("greetingBean")
        );

        // then
        Asserts.assertEquals(actual, "true");
        verifyZeroInteractions(beanContext);
    }

    @Test
    public void unsafeExecuteWithExistedButNotAllowedBeanTest() {
        // given
        JavascriptService instance = new JavascriptService(
            beanContext
        );
        singletonFactory.addSingleton("greetingBean", new GreetingBean());
        singletonFactory.addSingleton("sumBean", new SumBean());

        // when
        Object actual = instance.unsafeExecute(
            "getBean('sumBean') === null && getBean('greetingBean') !== null",
            Collections.emptyMap(),
            Collections.singletonList("greetingBean")
        );

        // then
        Asserts.assertEquals(actual, "true");
    }

    @Test
    public void unsafeExecuteWithAllowedButNotExistedBeanTest() {
        // given
        JavascriptService instance = new JavascriptService(
            beanContext
        );
        singletonFactory.addSingleton("greetingBean", new GreetingBean());

        // when
        Object actual = instance.unsafeExecute(
            "getBean('unknownBean') === null",
            Collections.emptyMap(),
            Collections.singletonList("unknownBean")
        );

        // then
        Asserts.assertEquals(actual, "true");
    }

    @Test
    public void unsafeExecuteWithModelParameterAndOverloadedMethodTest() {
        // given
        JavascriptService instance = new JavascriptService(
            beanContext
        );
        singletonFactory.addSingleton("modelBean", new ModelBean());

        // when
        Object actual = instance.unsafeExecute(
            "var bean = getBean('modelBean');" +
                "var models = bean.models(model);" +
                "models.size() + '-' + models.get(0).name + '-' +" +
                "bean['find(java.lang.String,long)'](model.name, 5)",
            Collections.singletonMap("model", new Model("Codex")),
            Collections.singletonList("modelBean")
        );

        // then
        Asserts.assertEquals(actual, "1-Codex-string:Codex:5");
    }

    @Test
    public void unsafeExecuteWithNestedExecuteTest() {
        // given
        JavascriptService instance = new JavascriptService(
            beanContext
        );
        singletonFactory.addSingleton("nestedBean", new NestedBean(instance));

        // when
        Object actual = instance.unsafeExecute(
            "getBean('nestedBean').run('typeof getBean + typeof secret')" +
                "+ '-' + typeof getBean",
            Collections.singletonMap("secret", "secret"),
            Collections.singletonList("nestedBean")
        );

        // then
        Asserts.assertEquals(actual, "undefinedundefined-function");
    }

    @Test
    public void executeWithConsoleAndLoggerTest() {
        // given
        JavascriptService instance = new JavascriptService(
            beanContext
        );

        // when
        Object actual = instance.execute(
            "console.log('hello', 1, null);" +
                "console.log();" +
                "logger.trace('hello');" +
                "logger.debug('hello {}', 1);" +
                "logger.info('hello {}', 'world');" +
                "logger.warn('hello {} {}', 1, 2);" +
                "logger.error('hello');" +
                "'done'",
            Collections.emptyMap()
        );

        // then
        Asserts.assertEquals(actual, "done");
    }

    public static class GreetingBean {

        public String greet(String name) {
            return "Hello " + name;
        }
    }

    public static class SumBean {

        public int sum(int a, int b) {
            return a + b;
        }
    }

    public static class CharacterBean {

        public Character first(String value) {
            return value.charAt(0);
        }
    }

    public static class DangerousBean {

        public ClassLoader classLoader() {
            return getClass().getClassLoader();
        }

        public Runtime runtime() {
            return Runtime.getRuntime();
        }

        public File file() {
            return new File("test");
        }
    }

    @Test
    public void executeInfiniteScriptTest() {
        // given
        JavascriptService instance = new JavascriptService(
            beanContext
        );

        // when
        Throwable e = assertTimeout(() ->
            instance.execute(
                "try { while (true) {} } catch (e) { 'caught' }",
                Collections.emptyMap()
            )
        );

        // then
        Asserts.assertEqualsType(
            e,
            JavascriptExecutionTimeoutException.class
        );
    }

    @Test
    public void unsafeExecuteInfiniteScriptTest() {
        // given
        JavascriptService instance = new JavascriptService(
            beanContext
        );
        singletonFactory.addSingleton("greetingBean", new GreetingBean());

        // when
        Throwable e = assertTimeout(() ->
            instance.unsafeExecute(
                "" +
                    "var greeter = getBean('greetingBean');" +
                    "while (true) { greeter.greet('a'); }",
                Collections.emptyMap(),
                Collections.singletonList("greetingBean")
            )
        );

        // then
        Asserts.assertEqualsType(
            e,
            JavascriptExecutionTimeoutException.class
        );
    }

    @Test
    public void unsafeExecuteNestedInfiniteScriptCannotBeCaughtTest() {
        // given
        JavascriptService instance = new JavascriptService(
            beanContext
        );
        singletonFactory.addSingleton(
            "nestedBean",
            new NestedBean(instance)
        );

        // when
        Throwable e = assertTimeout(() ->
            instance.unsafeExecute(
                "" +
                    "var nested = getBean('nestedBean');" +
                    "try {" +
                    "  nested.run('while (true) {}');" +
                    "} catch (e) {" +
                    "  'caught'" +
                    "}",
                Collections.emptyMap(),
                Collections.singletonList("nestedBean")
            )
        );

        // then
        Asserts.assertEqualsType(
            e,
            JavascriptExecutionTimeoutException.class
        );
        Asserts.assertEquals(
            instance.execute("'ok'", Collections.emptyMap()),
            "ok"
        );
    }

    private Throwable assertTimeout(Runnable runnable) {
        JavascriptContextFactory factory = JavascriptContextFactory
            .getInstance();
        long maxExecutionTime = factory.getMaxExecutionTime();
        factory.setMaxExecutionTime(200L);
        try {
            return Asserts.assertThrows(runnable::run);
        } finally {
            factory.setMaxExecutionTime(maxExecutionTime);
        }
    }

    @Getter
    @AllArgsConstructor
    public static class Model {

        private final String name;
    }

    public static class ModelBean {

        public List<Model> models(Model model) {
            return Collections.singletonList(model);
        }

        public String find(String name, long id) {
            return "string:" + name + ":" + id;
        }

        public String find(Object value, long id) {
            return "object:" + value + ":" + id;
        }
    }

    @AllArgsConstructor
    public static class NestedBean {

        private final JavascriptService javascriptService;

        public String run(String script) {
            return (String) javascriptService.execute(
                script,
                Collections.emptyMap()
            );
        }
    }
}
