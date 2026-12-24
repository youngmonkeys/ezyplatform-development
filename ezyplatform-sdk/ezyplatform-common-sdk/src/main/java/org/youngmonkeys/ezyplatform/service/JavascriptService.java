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

package org.youngmonkeys.ezyplatform.service;

import com.tvd12.ezyfox.bean.EzyBeanContext;
import com.tvd12.ezyfox.bean.impl.EzyBeanKey;
import com.tvd12.ezyfox.util.EzyLoggable;
import lombok.AllArgsConstructor;
import org.mozilla.javascript.BaseFunction;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.NativeArray;
import org.mozilla.javascript.NativeObject;
import org.mozilla.javascript.Scriptable;
import org.mozilla.javascript.ScriptableObject;
import org.mozilla.javascript.Undefined;
import org.youngmonkeys.ezyplatform.util.JavascriptContextFactory;
import org.youngmonkeys.ezyplatform.util.JavascriptParameters;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.tvd12.ezyfox.io.EzyStrings.isBlank;
import static org.mozilla.javascript.Context.jsToJava;
import static org.mozilla.javascript.ScriptableObject.getProperty;
import static org.youngmonkeys.ezyplatform.constant.CommonConstants.NULL_STRING;
import static org.youngmonkeys.ezyplatform.constant.CommonConstants.ZERO;

public class JavascriptService extends EzyLoggable {

    private final EzyBeanContext beanContext;

    public JavascriptService(
        EzyBeanContext beanContext
    ) {
        this.beanContext = beanContext;
    }

    public Object execute(
        String script,
        Map<String, Object> parameters
    ) {
        return execute(
            parameters,
            new DefaultJavascriptFunction(script)
        );
    }

    public Object execute(
        Map<String, Object> parameters,
        JavascriptFunction func
    ) {
        try (Context context = JavascriptContextFactory
            .getInstance()
            .enterContext()
        ) {
            Scriptable scope = newScope(context);
            JavascriptParameters.putPureParameters(
                context,
                scope,
                parameters
            );
            return func.run(context, scope);
        }
    }

    public Object unsafeExecute(
        String script,
        Map<String, Object> parameters,
        Collection<String> allowedBeanNames
    ) {
        return unsafeExecute(
            parameters,
            new DefaultJavascriptFunction(script),
            allowedBeanNames
        );
    }

    /**
     * Executes JavaScript which can call the public methods of the
     * allowed beans and of the Java objects in the parameters.
     *
     * <p>The script and function passed to this method must come from trusted
     * application configuration or code. Do not pass user-controlled JavaScript
     * here because it can do everything that the allowed beans can do.</p>
     */
    public Object unsafeExecute(
        Map<String, Object> parameters,
        JavascriptFunction func,
        Collection<String> allowedBeanNames
    ) {
        try (Context context = JavascriptContextFactory
            .getInstance()
            .enterContext()
        ) {
            Scriptable scope = newScope(context);
            for (Map.Entry<String, Object> e : parameters.entrySet()) {
                scope.put(
                    e.getKey(),
                    scope,
                    Context.javaToJS(e.getValue(), scope)
                );
            }
            scope.put(
                "getBean",
                scope,
                new GetBeanFunction(
                    beanContext,
                    allowedBeanNames
                )
            );
            return func.run(context, scope);
        }
    }

    private Scriptable newScope(Context context) {
        Scriptable scope = context.initSafeStandardObjects();
        Scriptable console = context.newObject(scope);
        putLogFunction(console, "log", Console.getInstance()::log);
        scope.put("console", scope, console);
        Scriptable scriptLogger = context.newObject(scope);
        putLogFunction(scriptLogger, "trace", logger::trace);
        putLogFunction(scriptLogger, "debug", logger::debug);
        putLogFunction(scriptLogger, "info", logger::info);
        putLogFunction(scriptLogger, "warn", logger::warn);
        putLogFunction(scriptLogger, "error", logger::error);
        scope.put("logger", scope, scriptLogger);
        return scope;
    }

    private static void putLogFunction(
        Scriptable target,
        String name,
        BiConsumer<String, Object[]> log
    ) {
        ScriptableObject.putProperty(
            target,
            name,
            new LogFunction(log)
        );
    }

    public interface JavascriptFunction {

        Object run(Object context, Object scope);
    }

    @AllArgsConstructor
    public static class GetBeanFunction extends BaseFunction {

        private final EzyBeanContext beanContext;
        private final Collection<String> allowedBeanNames;

        @Override
        public Object call(
            Context context,
            Scriptable scope,
            Scriptable thisObj,
            Object[] args
        ) {
            if (args.length == ZERO || args[0] == null) {
                return null;
            }
            String beanName = Context.toString(args[0]);
            if (!allowedBeanNames.contains(beanName)) {
                return null;
            }
            Object bean = beanContext
                .getSingletonFactory()
                .getSingleton(EzyBeanKey.of(beanName, Object.class));
            return bean == null
                ? null
                : Context.javaToJS(bean, scope);
        }
    }

    @AllArgsConstructor
    private static class LogFunction extends BaseFunction {

        private final BiConsumer<String, Object[]> log;

        @Override
        public Object call(
            Context context,
            Scriptable scope,
            Scriptable thisObj,
            Object[] args
        ) {
            if (args.length > ZERO) {
                Object[] values = Stream.of(args)
                    .skip(1)
                    .map(Context::toString)
                    .toArray();
                log.accept(Context.toString(args[0]), values);
            }
            return Undefined.instance;
        }
    }

    public static class Console {

        private static final Console INSTANCE = new Console();

        private Console() {}

        public static Console getInstance() {
            return INSTANCE;
        }

        private void log(String message, Object[] args) {
            log(
                Stream.concat(
                    Stream.of(message),
                    Stream.of(args)
                ).toArray()
            );
        }

        public void log(Object... args) {
            System.out.println(
                Stream.of(args)
                    .map(String::valueOf)
                    .collect(Collectors.joining(" "))
            );
        }
    }

    @AllArgsConstructor
    public static class DefaultJavascriptFunction
        implements JavascriptFunction {

        private final String script;

        @Override
        public Object run(Object context, Object scope) {
            if (isBlank(script)) {
                return NULL_STRING;
            }
            Object result = ((Context) context).evaluateString(
                (Scriptable) scope,
                script,
                NULL_STRING,
                ZERO,
                NULL_STRING
            );
            if (result == null || result instanceof Undefined) {
                return NULL_STRING;
            }
            return result.toString();
        }
    }

    @AllArgsConstructor
    public static class ObjectResultJavascriptFunction
        implements JavascriptFunction {

        private final String script;

        @Override
        public Object run(Object context, Object scope) {
            if (isBlank(script)) {
                return null;
            }
            Object result = ((Context) context).evaluateString(
                (Scriptable) scope,
                script,
                NULL_STRING,
                ZERO,
                NULL_STRING
            );
            if (result == null || result instanceof Undefined) {
                return null;
            }
            if (result instanceof NativeObject) {
                return toMap((NativeObject) result);
            }
            if (result instanceof NativeArray) {
                return toList((NativeArray) result);
            }
            return jsToJava(result, Object.class);
        }

        public static Map<String, Object> toMap(NativeObject obj) {
            Map<String, Object> map = new LinkedHashMap<>();

            for (Object id : obj.getIds()) {
                String key = String.valueOf(id);
                Object value = id instanceof Integer
                    ? obj.get((Integer) id, obj)
                    : obj.get(key, obj);
                map.put(key, unwrap(value));
            }
            return map;
        }

        public static List<Object> toList(NativeArray arr) {
            List<Object> list = new ArrayList<>();

            long len = arr.getLength();
            for (int i = 0; i < len; i++) {
                Object value = getProperty(arr, i);
                list.add(unwrap(value));
            }
            return list;
        }

        public static Object unwrap(Object value) {
            if (value == null
                || value instanceof Undefined
                || value == Scriptable.NOT_FOUND
            ) {
                return null;
            }
            if (value instanceof NativeObject) {
                return toMap((NativeObject) value);
            }
            if (value instanceof NativeArray) {
                return toList((NativeArray) value);
            }
            if (value instanceof Number
                || value instanceof Boolean
                || value instanceof String
            ) {
                return value;
            }
            return jsToJava(value, Object.class);
        }
    }
}
