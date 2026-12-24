package com.hp.stalwartcompat;

import java.io.IOException;
import java.util.*;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;

// 模型只有静态方盒数据。仅在核验过的客户端快照中读取已知图集的数值和部件名。
// 不定义旧类，不解释控制流，也不保留方法、指令或原始字节。
final class LocalGeometry {
    static final String PREFIX = "net/mcreator/stalwartdungeons/client/model/Model";
    static final Set<String> NAMES = Set.of("awfulghast", "chorundum_helmet", "giddyblaze", "incompletewither",
            "netherkeeper", "netherwartcocoon", "propulk", "reinforcedblaze", "shelterer", "shelterer_without_armor",
            "shulker_cannon", "tnt_pr", "tungsten_helmet");
    record Box(int u, int v, float x, float y, float z, float width, float height, float depth, float inflate, boolean mirror) {}
    record Part(int parent, int index, String name, List<Box> boxes, float x, float y, float z, float pitch, float yaw, float roll) {}
    record Mesh(int width, int height, List<Part> parts) {}
    private static final String GEOM = "net/minecraft/client/model/geom/";
    private static final String BUILDERS = GEOM + "builders/";

    static Mesh read(byte[] data) throws IOException {
        var info = new ClassNode();
        new ClassReader(data).accept(info, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        var layer = info.methods.stream().filter(m -> m.desc.equals("()L" + BUILDERS + "LayerDefinition;"))
                .findFirst().orElseThrow(() -> new IOException("Missing model metadata"));
        var pieces = new ArrayList<Part>();
        var boxes = new ArrayList<Box>();
        var numbers = new ArrayList<Float>();
        int parent = -1, root = -1, u = 0, v = 0;
        String name = null;
        boolean mirror = false;
        for (var node : layer.instructions) {
            int op = node.getOpcode();
            if (node instanceof VarInsnNode var && op == Opcodes.ALOAD) parent = var.var;
            else if (node instanceof LdcInsnNode l && l.cst instanceof String text) name = text;
            else if (node instanceof LdcInsnNode l && l.cst instanceof Number value) numbers.add(value.floatValue());
            else if (node instanceof IntInsnNode value) numbers.add((float)value.operand);
            else if (op >= Opcodes.ICONST_M1 && op <= Opcodes.ICONST_5) numbers.add((float)(op-Opcodes.ICONST_0));
            else if (op >= Opcodes.FCONST_0 && op <= Opcodes.FCONST_2) numbers.add((float)(op-Opcodes.FCONST_0));
            else if (node instanceof MethodInsnNode m) {
                if (m.owner.equals(BUILDERS+"MeshDefinition") && m.desc.endsWith("/PartDefinition;")) {
                    root = slot(node);
                } else if (m.owner.equals(BUILDERS+"CubeListBuilder")) {
                    if (m.desc.startsWith("(II)")) {
                        require(numbers, 2);
                        u = numbers.get(0).intValue();
                        v = numbers.get(1).intValue();
                    } else if (m.desc.startsWith("(FFFFFFL")) {
                        require(numbers, 7);
                        boxes.add(new Box(u, v, numbers.get(0), numbers.get(1), numbers.get(2), numbers.get(3),
                                numbers.get(4), numbers.get(5), numbers.get(6), mirror));
                    } else if (m.desc.startsWith("(Z)")) {
                        require(numbers, 1);
                        mirror = numbers.getFirst() != 0;
                    } else if (m.desc.startsWith("()")) mirror = op != Opcodes.INVOKESTATIC;
                    else throw new IOException("Unknown cuboid metadata");
                    numbers.clear();
                } else if (m.owner.equals(BUILDERS+"PartDefinition")) {
                    if (numbers.size() == 3) numbers.addAll(List.of(0F, 0F, 0F));
                    require(numbers, 6);
                    if (parent < 0 || root < 0 || name == null) throw new IOException("Invalid model hierarchy");
                    pieces.add(new Part(parent == root ? -1 : parent, slot(node), name, List.copyOf(boxes),
                            numbers.get(0), numbers.get(1), numbers.get(2), numbers.get(3), numbers.get(4), numbers.get(5)));
                    boxes.clear();
                    numbers.clear();
                    name = null;
                } else if (m.owner.equals(BUILDERS+"LayerDefinition")) {
                    require(numbers, 2);
                    return new Mesh(numbers.get(0).intValue(), numbers.get(1).intValue(), List.copyOf(pieces));
                }
            }
        }
        throw new IOException("Missing model atlas dimensions");
    }

    private static int slot(AbstractInsnNode node) throws IOException {
        if (node.getNext() instanceof VarInsnNode binding && binding.getOpcode() == Opcodes.ASTORE) return binding.var;
        throw new IOException("Missing model part identifier");
    }

    private static void require(List<Float> values, int size) throws IOException {
        if (values.size() != size) throw new IOException("Unexpected model metadata length: " + values.size());
    }
}
