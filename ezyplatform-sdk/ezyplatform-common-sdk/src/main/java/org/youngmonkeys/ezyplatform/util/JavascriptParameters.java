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

package org.youngmonkeys.ezyplatform.util;

import org.mozilla.javascript.Context;
import org.mozilla.javascript.Scriptable;
import org.mozilla.javascript.ScriptableObject;

import java.lang.reflect.Array;
import java.util.Collection;
import java.util.Map;

public final class JavascriptParameters {

    private final Context context;
    private final Scriptable scope;
    private int elementCount;

    public static final int MAX_DEPTH = 32;
    public static final int MAX_ELEMENTS = 100_000;
    private static final String PATTERN_ARRAY_INDEX = "0|[1-9][0-9]{0,9}";

    private JavascriptParameters(Context context, Scriptable scope) {
        this.context = context;
        this.scope = scope;
    }

    public static void putPureParameters(
        Context context,
        Scriptable scope,
        Map<String, Object> parameters
    ) {
        JavascriptParameters converter = new JavascriptParameters(
            context,
            scope
        );
        for (Map.Entry<String, Object> e : parameters.entrySet()) {
            String name = e.getKey();
            scope.put(
                name,
                scope,
                converter.toPureValue(name, e.getValue(), 1)
            );
        }
    }

    private Object toPureValue(
        String path,
        Object value,
        int depth
    ) {
        if (value == null
            || value instanceof Boolean
            || value instanceof Number
        ) {
            return value;
        }
        if (value instanceof CharSequence || value instanceof Character) {
            return value.toString();
        }
        if (value instanceof Map) {
            Map<?, ?> map = (Map<?, ?>) value;
            checkLimits(path, depth, map.size());
            return toPureObject(path, map, depth);
        }
        if (value instanceof Collection) {
            Collection<?> collection = (Collection<?>) value;
            checkLimits(path, depth, collection.size());
            return toPureArray(path, collection.toArray(), depth);
        }
        if (value.getClass().isArray()) {
            int length = Array.getLength(value);
            checkLimits(path, depth, length);
            Object[] items = new Object[length];
            for (int i = 0; i < length; ++i) {
                items[i] = Array.get(value, i);
            }
            return toPureArray(path, items, depth);
        }
        throw new IllegalArgumentException(
            "javascript parameter: " + path +
                " has unsupported type: " + value.getClass().getName()
        );
    }

    private Scriptable toPureObject(
        String path,
        Map<?, ?> map,
        int depth
    ) {
        Scriptable object = context.newObject(scope);
        for (Map.Entry<?, ?> e : map.entrySet()) {
            String key = String.valueOf(e.getKey());
            Object value = toPureValue(
                path + "." + key,
                e.getValue(),
                depth + 1
            );
            if (isArrayIndex(key)) {
                ScriptableObject.putProperty(
                    object,
                    Integer.parseInt(key),
                    value
                );
            } else {
                ScriptableObject.putProperty(object, key, value);
            }
        }
        return object;
    }

    private Scriptable toPureArray(
        String path,
        Object[] items,
        int depth
    ) {
        Object[] values = new Object[items.length];
        for (int i = 0; i < items.length; ++i) {
            values[i] = toPureValue(
                path + "[" + i + "]",
                items[i],
                depth + 1
            );
        }
        return context.newArray(scope, values);
    }

    private boolean isArrayIndex(String key) {
        return key.matches(PATTERN_ARRAY_INDEX)
            && Long.parseLong(key) <= Integer.MAX_VALUE;
    }

    private void checkLimits(String path, int depth, int size) {
        if (depth > MAX_DEPTH) {
            throw new IllegalArgumentException(
                "javascript parameter: " + path +
                    " is nested deeper than: " + MAX_DEPTH
            );
        }
        if (size > MAX_ELEMENTS - elementCount) {
            throw new IllegalArgumentException(
                "javascript parameter: " + path +
                    " exceeds max elements: " + MAX_ELEMENTS
            );
        }
        elementCount += size;
    }
}
