package org.genealogyarchive.candidate;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;

/** Something real, with one of its methods wrapped. */
final class Proxies {

    interface Call {
        void run() throws Exception;
    }

    interface Around {
        void call(Call real) throws Exception;
    }

    private Proxies() {
    }

    /** @param method the name of a method without a result */
    static <T> T on(Class<T> type, T real, String method, Around around) {
        return type.cast(Proxy.newProxyInstance(Proxies.class.getClassLoader(), new Class<?>[] {type}, (proxy, m, args) -> {
            if (m.getName().equals(method)) {
                around.call(() -> invoke(real, m, args));
                return null;
            }
            return m.getName().equals("equals") && m.getDeclaringClass() == Object.class ? proxy == args[0] : invoke(real, m, args);
        }));
    }

    private static Object invoke(Object real, java.lang.reflect.Method m, Object[] args) throws Exception {
        try {
            return m.invoke(real, args);
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof Exception x) {
                throw x;
            }
            throw (Error) e.getCause();
        }
    }
}
