package org.genealogyarchive.places;

import org.genealogyarchive.data.JurisdictionLinkRepository.StoredLink;
import org.genealogyarchive.people.Provenance;
import org.genealogyarchive.people.ProvenanceView;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Finding 115-01: the stored references to a Record and a Citation have no place in anything that the services of Places
 * return. What a reader may see of them is a {@link ProvenanceView}.
 */
class PlacesResultTypesTest {

    private static void collect(Type t, Set<Class<?>> seen) {
        if (t instanceof ParameterizedType p) {
            collect(p.getRawType(), seen);
            for (Type a : p.getActualTypeArguments()) {
                collect(a, seen);
            }
        } else if (t instanceof Class<?> c && seen.add(c) && c.isRecord()) {
            for (RecordComponent r : c.getRecordComponents()) {
                collect(r.getGenericType(), seen);
            }
        }
    }

    private static Set<Class<?>> reachable(Type t) {
        Set<Class<?>> seen = new HashSet<>();
        collect(t, seen);
        return seen;
    }

    @Test
    void sec007_noServiceOfPlacesReturnsStoredReferences() {
        Set<Class<?>> all = new HashSet<>();
        for (Class<?> service : List.of(PlaceService.class, JurisdictionService.class, PlaceTypeService.class)) {
            List<Method> methods = Arrays.stream(service.getDeclaredMethods()).filter(m -> Modifier.isPublic(m.getModifiers())).toList();
            assertThat(methods).isNotEmpty();
            for (Method m : methods) {
                Set<Class<?>> types = reachable(m.getGenericReturnType());
                assertThat(types).as(m.toString()).doesNotContain(Provenance.class);
                assertThat(types).as(m.toString()).noneMatch(c -> c.getName().startsWith("org.genealogyarchive.data."));
                all.addAll(types);
            }
        }
        assertThat(all).as("the control: nested results are looked at").contains(PlaceName.class, JurisdictionLink.class, JurisdictionCycles.Step.class, ProvenanceView.class);
        assertThat(reachable(StoredLink.class)).as("the control: stored references are recognised").contains(Provenance.class);
    }
}
