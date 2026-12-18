package org.cyclops.integratedterminals.modcompat.integratedcrafting;

import com.google.common.collect.Lists;
import com.google.common.collect.Maps;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * Builds the tree that is shown for a job and the jobs it depends on, where one job may be needed by several others.
 *
 * Jobs that are split over several crafting interfaces are needed by every copy of the jobs that need them,
 * so the dependencies of a large job form a dense web rather than a tree.
 * Expanding that web into a tree repeats each shared job once for every path to it,
 * which grows exponentially with the depth of the web and can stall the server for minutes.
 *
 * Here, each job is built once: the first time it is reached it is built with its dependencies,
 * every later time only a reference to it is made, without dependencies.
 * The size of the tree is then linear in the number of jobs.
 */
public final class SharedDependencyTree {

    private SharedDependencyTree() {
    }

    /**
     * @param root           The job to build the tree for.
     * @param key            The identity of a job.
     * @param dependenciesOf The jobs that a job depends on.
     * @param make           Makes the node of a job from the nodes of its dependencies.
     * @param reference      Makes a node for a job that was already built, from the node that was built for it.
     *                       It should not contain dependencies.
     * @param <J>            The job type.
     * @param <P>            The node type.
     * @return The node of the root job.
     */
    public static <J, P> P build(J root, Function<J, Object> key, Function<J, Collection<J>> dependenciesOf,
                                 BiFunction<J, List<P>, P> make, Function<P, P> reference) {
        return build(root, key, dependenciesOf, make, reference, Maps.newHashMap());
    }

    private static <J, P> P build(J job, Function<J, Object> key, Function<J, Collection<J>> dependenciesOf,
                                  BiFunction<J, List<P>, P> make, Function<P, P> reference, Map<Object, P> built) {
        Object id = key.apply(job);
        if (built.containsKey(id)) {
            P existing = built.get(id);
            // A job that is still being built here depends on itself through another job: do not follow it again.
            return existing == null ? null : reference.apply(existing);
        }
        built.put(id, null);
        List<P> dependencies = Lists.newArrayList();
        for (J dependency : dependenciesOf.apply(job)) {
            P node = build(dependency, key, dependenciesOf, make, reference, built);
            if (node != null) {
                dependencies.add(node);
            }
        }
        P node = make.apply(job, dependencies);
        built.put(id, node);
        return node;
    }
}
