package fr.piko.client.stellaria;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.piko.Piko;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

/**
 * Modele en voxels lu dans assets/piko/voxels (geometrie generee par script) :
 * des paves de couleur unie, regroupes en parties articulables, dessines en sommets colores sur une texture
 * blanche. Coordonnees en pixels de modele, comme les ModelPart (y vers le bas, avant de la creature en -Z).
 */
public final class VoxelModel {
    /** Texture blanche : la couleur vient des sommets. */
    public static final ResourceLocation WHITE = Piko.id("textures/entity/voxel_white.png");
    private static final float[][] NORMALS = {{0, 1, 0}, {0, -1, 0}, {0, 0, -1}, {0, 0, 1}, {1, 0, 0}, {-1, 0, 0}};

    /** Une partie : son pivot et ses faces (4 sommets x 3 coordonnees, une normale et une couleur par face). */
    public record Part(float pivotX, float pivotY, float pivotZ, float[] corners, byte[] normals, int[] colors) {}

    private final Map<String, Part> parts;

    private VoxelModel(Map<String, Part> parts) {
        this.parts = parts;
    }

    public static VoxelModel load(ResourceLocation location) {
        try (Reader reader = Minecraft.getInstance().getResourceManager().getResourceOrThrow(location).openAsReader()) {
            JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
            JsonArray palette = json.getAsJsonArray("palette");
            int[] colors = new int[palette.size()];
            for (int i = 0; i < colors.length; i++) {
                colors[i] = 0xFF000000 | Integer.parseInt(palette.get(i).getAsString().substring(1), 16);
            }
            Map<String, Part> parts = new HashMap<>();
            for (JsonElement element : json.getAsJsonArray("parts")) {
                JsonObject part = element.getAsJsonObject();
                JsonArray pivot = part.getAsJsonArray("pivot");
                List<float[]> faces = new ArrayList<>();
                List<Integer> faceNormals = new ArrayList<>(), faceColors = new ArrayList<>();
                for (JsonElement b : part.getAsJsonArray("boxes")) {
                    JsonArray box = b.getAsJsonArray();
                    float x0 = box.get(0).getAsFloat(), y0 = box.get(1).getAsFloat(), z0 = box.get(2).getAsFloat();
                    float x1 = box.get(3).getAsFloat(), y1 = box.get(4).getAsFloat(), z1 = box.get(5).getAsFloat();
                    int color = colors[box.get(6).getAsInt()];
                    int mask = box.get(7).getAsInt();
                    // Bits du voxeliseur (reperes de la grille : y vers le haut, x vers l'est), traduits en repere de modele
                    if ((mask & 1) != 0) add(faces, faceNormals, faceColors, 0, color, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1);
                    if ((mask & 2) != 0) add(faces, faceNormals, faceColors, 1, color, x0, y0, z0, x0, y0, z1, x1, y0, z1, x1, y0, z0);
                    if ((mask & 4) != 0) add(faces, faceNormals, faceColors, 2, color, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0);
                    if ((mask & 8) != 0) add(faces, faceNormals, faceColors, 3, color, x0, y0, z1, x0, y1, z1, x1, y1, z1, x1, y0, z1);
                    if ((mask & 16) != 0) add(faces, faceNormals, faceColors, 4, color, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0);
                    if ((mask & 32) != 0) add(faces, faceNormals, faceColors, 5, color, x0, y0, z0, x0, y1, z0, x0, y1, z1, x0, y0, z1);
                }
                float[] corners = new float[faces.size() * 12];
                byte[] normals = new byte[faces.size()];
                int[] faceColor = new int[faces.size()];
                for (int i = 0; i < faces.size(); i++) {
                    System.arraycopy(faces.get(i), 0, corners, i * 12, 12);
                    normals[i] = faceNormals.get(i).byteValue();
                    faceColor[i] = faceColors.get(i);
                }
                parts.put(part.get("name").getAsString(), new Part(pivot.get(0).getAsFloat(), pivot.get(1).getAsFloat(),
                        pivot.get(2).getAsFloat(), corners, normals, faceColor));
            }
            return new VoxelModel(parts);
        } catch (Exception e) {
            Piko.LOGGER.error("Modele voxel illisible : {}", location, e);
            return new VoxelModel(Map.of());
        }
    }

    private static void add(List<float[]> faces, List<Integer> normals, List<Integer> colors, int normal, int color, float... corners) {
        faces.add(corners);
        normals.add(normal);
        colors.add(color);
    }

    public Part part(String name) {
        return parts.get(name);
    }

    /** Dessine une partie, deja placee par la pile de transformations (en pixels de modele). */
    public static void render(Part part, PoseStack poseStack, VertexConsumer consumer, int light, int overlay, int tint) {
        if (part == null) {
            return;
        }
        PoseStack.Pose pose = poseStack.last();
        int alpha = tint >>> 24;
        float[] c = part.corners();
        for (int face = 0; face < part.colors().length; face++) {
            float[] n = NORMALS[part.normals()[face]];
            int color = (part.colors()[face] & 0xFFFFFF) | (alpha << 24);
            for (int v = 0; v < 4; v++) {
                int i = face * 12 + v * 3;
                consumer.addVertex(pose, c[i] / 16f, c[i + 1] / 16f, c[i + 2] / 16f).setColor(color).setUv(0.5f, 0.5f)
                        .setOverlay(overlay).setLight(light).setNormal(pose, n[0], n[1], n[2]);
            }
        }
    }
}
