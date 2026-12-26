package io.github.ajaygodbole7.jnanoid;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Parameter;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

/**
 * Reflection sweep over every declared public method of the exported value types,
 * with {@code null} in each reference-parameter position. New
 * methods are covered automatically. Primitive arguments are deliberately invalid
 * (0), so the sweep also proves nulls are checked before anything else.
 */
class NullSweepTest {

    private static final Set<String> JDK_CONTRACTS = Set.of("equals", "hashCode", "toString");

    record Case(Method method, int position) {
        Parameter parameter() {
            return method.getParameters()[position];
        }

        @Override
        public String toString() {
            return method.getDeclaringClass().getSimpleName() + "." + method.getName() + " with null "
                    + parameter().getName();
        }
    }

    static List<Case> cases() {
        var cases = new ArrayList<Case>();
        for (Class<?> type : List.of(Alphabet.class, NanoId.class)) {
            for (Method method : type.getDeclaredMethods()) {
                if (!Modifier.isPublic(method.getModifiers())
                        || method.isSynthetic()
                        || JDK_CONTRACTS.contains(method.getName())) {
                    continue;
                }
                Class<?>[] parameterTypes = method.getParameterTypes();
                for (int i = 0; i < parameterTypes.length; i++) {
                    if (!parameterTypes[i].isPrimitive()) {
                        cases.add(new Case(method, i));
                    }
                }
            }
        }
        return cases;
    }

    @Test
    void sweepFindsEveryKnownReferenceParameter() {
        assertThat(cases().stream().map(Case::toString))
                .containsExactlyInAnyOrder(
                        "Alphabet.of with null alphabet",
                        "NanoId.of with null alphabet",
                        "NanoId.of with null alphabet",
                        "NanoId.of with null alphabet",
                        "NanoId.of with null random",
                        "NanoId.isValid with null text");
    }

    @TestFactory
    Stream<DynamicTest> nullIsRejectedWithIllegalArgumentNamingTheParameterOrIsInvalid() {
        return cases().stream().map(c -> DynamicTest.dynamicTest(c.toString(), () -> check(c)));
    }

    private static void check(Case c) throws IllegalAccessException {
        Parameter parameter = c.parameter();
        assertThat(parameter.isNamePresent()).as("compiled with -parameters").isTrue();
        Method method = c.method();
        Object receiver = Modifier.isStatic(method.getModifiers()) ? null : receiverFor(method.getDeclaringClass());
        Object[] args = new Object[method.getParameterCount()];
        for (int i = 0; i < args.length; i++) {
            args[i] = i == c.position() ? null : valueFor(method.getParameterTypes()[i]);
        }

        Object result = null;
        Throwable thrown = null;
        try {
            result = method.invoke(receiver, args);
        } catch (InvocationTargetException e) {
            thrown = e.getCause();
        }

        if (method.getName().equals("isValid")) {
            assertThat(thrown).isNull();
            assertThat(result).isEqualTo(false);
        } else {
            assertThat(thrown)
                    .isExactlyInstanceOf(IllegalArgumentException.class)
                    .hasMessage(parameter.getName() + " must not be null");
        }
    }

    private static Object receiverFor(Class<?> type) {
        if (type == Alphabet.class) {
            return Alphabet.URL_ALPHABET;
        }
        if (type == NanoId.class) {
            return NanoId.of(Alphabet.URL_ALPHABET);
        }
        return fail("no receiver for " + type);
    }

    private static Object valueFor(Class<?> type) {
        if (type == int.class) {
            return 0;
        }
        if (type == long.class) {
            return 0L;
        }
        if (type == double.class) {
            return 0.0;
        }
        if (type == Alphabet.class) {
            return Alphabet.URL_ALPHABET;
        }
        if (type == SecureRandom.class) {
            return new SecureRandom();
        }
        if (type == String.class) {
            return "a";
        }
        return fail("add a non-null value for " + type + " to the null sweep");
    }
}
