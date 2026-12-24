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
import org.mozilla.javascript.ContextFactory;
import org.mozilla.javascript.Scriptable;
import org.mozilla.javascript.WrapFactory;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class JavascriptContextFactory extends ContextFactory {

    private final WrapFactory wrapFactory;

    private static final List<String> BLOCKED_CLASS_NAMES =
        Collections.unmodifiableList(
            Arrays.asList(
                "java.io.PrintStream",
                "java.io.PrintWriter",
                "java.io.RandomAccessFile",
                "java.lang.Class",
                "java.lang.ClassLoader",
                "java.lang.Process",
                "java.lang.ProcessBuilder",
                "java.lang.ProcessImpl",
                "java.lang.Runtime",
                "java.lang.System",
                "java.lang.Thread",
                "java.lang.UNIXProcess",
                "java.net.URLClassLoader",
                "java.util.Formatter",
                "java.util.ServiceLoader"
            )
        );
    private static final List<String> BLOCKED_CLASS_NAME_PREFIXES =
        Collections.unmodifiableList(
            Arrays.asList(
                "com.sun.org.",
                "com.sun.rowset.",
                "com.tvd12.ezyfox.reflect.",
                "groovy.",
                "java.beans.",
                "java.io.File",
                "java.lang.instrument.",
                "java.lang.invoke.",
                "java.lang.management.",
                "java.lang.reflect.",
                "java.nio.channels.",
                "java.nio.file.",
                "java.rmi.",
                "java.util.jar.",
                "java.util.logging.",
                "java.util.zip.ZipFile",
                "javassist.",
                "javax.management.",
                "javax.naming.",
                "javax.script.",
                "javax.tools.",
                "jdk.internal.",
                "jdk.nashorn.",
                "ognl.",
                "org.mozilla.javascript.",
                "sun.misc.",
                "sun.nio.",
                "sun.reflect."
            )
        );
    private static final JavascriptContextFactory INSTANCE =
        new JavascriptContextFactory();

    private JavascriptContextFactory() {
        this.wrapFactory = new RestrictedWrapFactory();
    }

    public static JavascriptContextFactory getInstance() {
        return INSTANCE;
    }

    @Override
    protected Context makeContext() {
        Context context = super.makeContext();
        context.setClassShutter(this::isVisibleClass);
        context.setWrapFactory(wrapFactory);
        return context;
    }

    private boolean isVisibleClass(String className) {
        return !BLOCKED_CLASS_NAMES.contains(className)
            && BLOCKED_CLASS_NAME_PREFIXES
                .stream()
                .noneMatch(className::startsWith);
    }

    private static class RestrictedWrapFactory extends WrapFactory {

        @Override
        public Scriptable wrapAsJavaObject(
            Context context,
            Scriptable scope,
            Object javaObject,
            Class<?> staticType
        ) {
            if (javaObject instanceof ClassLoader) {
                throw Context.reportRuntimeError(
                    "Access to Java class \"" +
                        javaObject.getClass().getName() +
                        "\" is prohibited."
                );
            }
            return super.wrapAsJavaObject(
                context,
                scope,
                javaObject,
                staticType
            );
        }
    }
}
