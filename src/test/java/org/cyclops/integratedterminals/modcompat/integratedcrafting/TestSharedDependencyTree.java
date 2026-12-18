package org.cyclops.integratedterminals.modcompat.integratedcrafting;

import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import org.junit.Test;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import static org.hamcrest.CoreMatchers.equalTo;
import static org.junit.Assert.assertThat;

public class TestSharedDependencyTree {

    /** A node of the built tree: the job, if it is a reference to a job built elsewhere, and its children. */
    private record Node(int job, boolean reference, List<Node> children) {
        int size() {
            int size = 1;
            for (Node child : children) {
                size += child.size();
            }
            return size;
        }
    }

    private static final class Web {
        final Map<Integer, List<Integer>> dependencies = Maps.newHashMap();
        int made;

        Web dependsOn(int job, int... on) {
            List<Integer> list = dependencies.computeIfAbsent(job, k -> Lists.newArrayList());
            for (int dependency : on) {
                list.add(dependency);
            }
            return this;
        }

        Collection<Integer> of(int job) {
            return dependencies.getOrDefault(job, List.of());
        }

        Node build(int root) {
            return SharedDependencyTree.build(root, job -> job, this::of,
                    (job, children) -> {
                        made++;
                        return new Node(job, false, children);
                    },
                    node -> new Node(node.job(), true, List.of()));
        }
    }

    @Test
    public void testATreeIsBuiltAsItIs() {
        Web web = new Web().dependsOn(1, 2, 3).dependsOn(2, 4);
        Node root = web.build(1);
        assertThat(root, equalTo(new Node(1, false, List.of(
                new Node(2, false, List.of(new Node(4, false, List.of()))),
                new Node(3, false, List.of())))));
        assertThat(web.made, equalTo(4));
    }

    @Test
    public void testASharedJobIsBuiltOnceAndReferencedAfter() {
        // 1 needs 2 and 3, both need 4, which needs 5
        Web web = new Web().dependsOn(1, 2, 3).dependsOn(2, 4).dependsOn(3, 4).dependsOn(4, 5);
        Node root = web.build(1);
        assertThat(root, equalTo(new Node(1, false, List.of(
                new Node(2, false, List.of(new Node(4, false, List.of(new Node(5, false, List.of()))))),
                new Node(3, false, List.of(new Node(4, true, List.of())))))));
        assertThat(web.made, equalTo(5));
    }

    @Test
    public void testASplitChainStaysSmall() {
        // Like a five-step chain where every step is split over six crafting interfaces:
        // every job of a step depends on all six jobs of the step below.
        // Expanded as a tree, one root has 1 + 6 + 36 + 216 + 1296 = 1555 nodes.
        int width = 6;
        int steps = 5;
        Web web = new Web();
        for (int step = 0; step < steps - 1; step++) {
            for (int i = 0; i < width; i++) {
                for (int j = 0; j < width; j++) {
                    web.dependsOn(step * 100 + i, (step + 1) * 100 + j);
                }
            }
        }
        Node root = web.build(0);
        assertThat(web.made, equalTo(1 + width * (steps - 1)));
        // Each job once in full, plus one reference for every other link to it
        assertThat(root.size(), equalTo(1 + width + (width * width) * (steps - 2)));
    }

    @Test
    public void testALoopIsNotFollowed() {
        Web web = new Web().dependsOn(1, 2).dependsOn(2, 1);
        Node root = web.build(1);
        assertThat(root, equalTo(new Node(1, false, List.of(new Node(2, false, List.of())))));
    }

    @Test
    public void testEachRootStartsAfresh() {
        Web web = new Web().dependsOn(1, 3).dependsOn(2, 3);
        assertThat(web.build(1), equalTo(new Node(1, false, List.of(new Node(3, false, List.of())))));
        assertThat(web.build(2), equalTo(new Node(2, false, List.of(new Node(3, false, List.of())))));
    }
}
