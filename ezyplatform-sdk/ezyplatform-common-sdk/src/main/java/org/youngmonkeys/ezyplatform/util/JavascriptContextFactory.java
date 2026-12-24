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

import org.mozilla.javascript.Callable;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.ContextFactory;
import org.mozilla.javascript.Scriptable;
import org.mozilla.javascript.WrapFactory;
import org.youngmonkeys.ezyplatform.exception.JavascriptExecutionTimeoutException;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class JavascriptContextFactory extends ContextFactory {

    private final WrapFactory wrapFactory;
    private volatile long maxExecutionTime;

    public static final long DEFAULT_MAX_EXECUTION_TIME = 10000L;
    private static final int INSTRUCTION_OBSERVER_THRESHOLD = 10000;
    private static final String DEADLINE_KEY =
        JavascriptContextFactory.class.getName() + ".deadline";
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
        this.maxExecutionTime = DEFAULT_MAX_EXECUTION_TIME;
    }

    public static JavascriptContextFactory getInstance() {
        return INSTANCE;
    }

    @Override
    protected Context makeContext() {
        Context context = super.makeContext();
        context.setClassShutter(this::isVisibleClass);
        context.setWrapFactory(wrapFactory);
        context.setInstructionObserverThreshold(
            INSTRUCTION_OBSERVER_THRESHOLD
        );
        return context;
    }

    @Override
    protected Object doTopCall(
        Callable callable,
        Context context,
        Scriptable scope,
        Scriptable thisObj,
        Object[] args
    ) {
        long timeout = maxExecutionTime;
        context.putThreadLocal(
            DEADLINE_KEY,
            System.currentTimeMillis() + timeout
        );
        try {
            return super.doTopCall(
                callable,
                context,
                scope,
                thisObj,
                args
            );
        } catch (ExecutionTimeoutError e) {
            throw new JavascriptExecutionTimeoutException(timeout);
        } finally {
            context.removeThreadLocal(DEADLINE_KEY);
        }
    }

    @Override
    protected void observeInstructionCount(
        Context context,
        int instructionCount
    ) {
        Object deadline = context.getThreadLocal(DEADLINE_KEY);
        if (deadline != null
            && System.currentTimeMillis() > (Long) deadline
        ) {
            throw new ExecutionTimeoutError();
        }
    }

    public long getMaxExecutionTime() {
        return maxExecutionTime;
    }

    public void setMaxExecutionTime(long maxExecutionTime) {
        if (maxExecutionTime <= 0) {
            throw new IllegalArgumentException(
                "maxExecutionTime must be greater than 0"
            );
        }
        this.maxExecutionTime = maxExecutionTime;
    }

    private boolean isVisibleClass(String className) {
        return !BLOCKED_CLASS_NAMES.contains(className)
            && BLOCKED_CLASS_NAME_PREFIXES
                .stream()
                .noneMatch(className::startsWith);
    }

    private static class ExecutionTimeoutError extends Error {

        private ExecutionTimeoutError() {
            super("javascript execution timeout", null, false, false);
        }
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
