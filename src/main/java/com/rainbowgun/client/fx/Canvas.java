package com.rainbowgun.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;

/** Where a shape is drawn: the vertex buffer, the pose, the camera it is relative to and the light it receives. */
public record Canvas(VertexConsumer vc, PoseStack.Pose pose, Vec3 cam, int light) {}
