package dev.novavisuals;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.sound.SoundEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.text.Text;
import net.minecraft.client.render.DrawStyle;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.debug.gizmo.GizmoDrawing;
import java.util.*;

public final class Visuals {
    private static void line(Vec3d a, Vec3d b, int color) { GizmoDrawing.line(a, b, color, 2f); }

    private static Vec3d ring(Vec3d c, double r, int i) {
        double a = Math.PI * 2 * i / 32;
        return c.add(Math.cos(a) * r, 0, Math.sin(a) * r);
    }

    // Визуалы только косметические и только вокруг себя, поэтому cheat = false
    public abstract static class Visual extends Module {
        Visual(String name) { super(name, Category.VISUALS, false); }
        void draw(float delta) {}
        void hud(DrawContext ctx) {}
    }

    public static class ChinaHat extends Visual {
        ChinaHat() { super("China Hat"); }
        private float height = 1.8f;
        @Override void draw(float delta) {
            if (!mc.gameRenderer.getCamera().isThirdPerson()) return;
            Vec3d p = mc.player.getLerpedPos(delta);
            height += (mc.player.getHeight() - height) * 0.2f;
            Vec3d base = p.add(0, height + 0.02, 0), top = base.add(0, 0.38, 0);
            for (int i = 0; i < 32; i++) {
                int color = Hud.rainbow(i / 32f);
                line(ring(base, 0.6, i), ring(base, 0.6, i + 1), color);
                line(ring(base, 0.6, i), top, color);
            }
        }
    }

    public static class JumpCircles extends Visual {
        private final Map<Vec3d, Integer> circles = new HashMap<>();
        private boolean ground;
        JumpCircles() { super("JumpCircles"); }
        @Override public void onTick() {
            if (ground && !mc.player.isOnGround() && mc.player.getVelocity().y > 0) circles.put(mc.player.getEntityPos().add(0, 0.05, 0), 0);
            ground = mc.player.isOnGround();
            circles.replaceAll((p, age) -> age + 1);
            circles.values().removeIf(age -> age > 15);
        }
        @Override void draw(float delta) {
            circles.forEach((c, age) -> {
                int color = (Hud.rainbow(age / 30f) & 0xFFFFFF) | (255 - age * 15) << 24;
                for (int i = 0; i < 32; i++) line(ring(c, age * 0.12, i), ring(c, age * 0.12, i + 1), color);
            });
        }
        @Override public void onDisable() { circles.clear(); }
    }

    public static class Trail extends Visual {
        private final ArrayDeque<Vec3d> points = new ArrayDeque<>();
        Trail() { super("Trail"); }
        @Override public void onTick() {
            points.add(mc.player.getEntityPos().add(0, 0.4, 0));
            if (points.size() > 30) points.removeFirst();
        }
        @Override void draw(float delta) {
            Vec3d last = null;
            int i = 0;
            for (Vec3d p : points) {
                if (last != null && last.squaredDistanceTo(p) < 16) line(last, p, Hud.rainbow(i++ / 30f));
                last = p;
            }
        }
        @Override public void onDisable() { points.clear(); }
    }

    public static class Crosshair extends Visual {
        Crosshair() { super("Crosshair"); }
        @Override void hud(DrawContext ctx) {
            var m = ctx.getMatrices();
            int c = Hud.rainbow(0);
            m.pushMatrix();
            m.translate(ctx.getScaledWindowWidth() / 2.0f - 0.5f, ctx.getScaledWindowHeight() / 2.0f - 0.5f);
            ctx.fill(-6, 0, -2, 1, c);
            ctx.fill(3, 0, 7, 1, c);
            ctx.fill(0, -6, 1, -2, c);
            ctx.fill(0, 3, 1, 7, c);
            m.popMatrix();
        }
    }

    public static class Buffs extends Visual {
        Buffs() { super("Buffs HUD"); }
        @Override void hud(DrawContext ctx) {
            int y = ctx.getScaledWindowHeight() / 2;
            for (var e : mc.player.getStatusEffects()) {
                int sec = e.getDuration() / 20;
                String time = e.isInfinite() ? "∞" : String.format("%d:%02d", sec / 60, sec % 60);
                String text = e.getEffectType().value().getName().getString() + " " + (e.getAmplifier() + 1) + "  " + time;
                ctx.fill(4, y - 2, mc.textRenderer.getWidth(text) + 14, y + 10, 0xB011131F);
                ctx.fill(4, y - 2, 6, y + 10, 0xFF000000 | e.getEffectType().value().getColor());
                ctx.drawTextWithShadow(mc.textRenderer, text, 10, y, 0xFFFFFFFF);
                y += 14;
            }
        }
    }

    public static class Info extends Visual {
        Info() { super("Info HUD"); }
        @Override void hud(DrawContext ctx) {
            var p = mc.player.getBlockPos();
            String text = "FPS " + mc.getCurrentFps() + "  XYZ " + p.getX() + " " + p.getY() + " " + p.getZ();
            ctx.drawTextWithShadow(mc.textRenderer, text, 6, ctx.getScaledWindowHeight() - 12, Hud.rainbow(0.3f));
        }
    }

    public static class Fireflies extends Visual {
        Fireflies() { super("Fireflies"); }
        @Override public void onTick() {
            var r = mc.player.getRandom();
            if (r.nextInt(3) != 0) return;
            mc.particleManager.addParticle(ParticleTypes.END_ROD,
                mc.player.getX() + r.nextDouble() * 16 - 8, mc.player.getY() + r.nextDouble() * 4,
                mc.player.getZ() + r.nextDouble() * 16 - 8, 0, 0.01, 0);
        }
    }

    public static class HitParticles extends Visual {
        private int last;
        HitParticles() { super("HitParticles"); }
        @Override public void onTick() {
            if (last > 0) { last--; return; }
            if (!(mc.targetedEntity instanceof LivingEntity l) || l.hurtTime < 9) return;
            var r = mc.player.getRandom();
            for (int i = 0; i < 20; i++) {
                mc.particleManager.addParticle(ParticleTypes.END_ROD, l.getX(), l.getY() + l.getHeight() / 2, l.getZ(),
                    r.nextGaussian() * 0.12, r.nextGaussian() * 0.12, r.nextGaussian() * 0.12);
            }
            last = 8;
        }
    }

    // Рамки с проверкой глубины: за стенами не видны
    public static class HitBoxes extends Visual {
        HitBoxes() { super("HitBoxes"); }
        @Override void draw(float delta) {
            for (var e : mc.world.getEntities()) {
                if (e == mc.player || !(e instanceof LivingEntity) || e.isInvisible() || e.squaredDistanceTo(mc.player) > 1024) continue;
                var box = e.getBoundingBox().offset(e.getLerpedPos(delta).subtract(e.getEntityPos()));
                GizmoDrawing.box(box, DrawStyle.stroked(Hud.rainbow(0.5f)));
            }
        }
    }

    public static class TargetHud extends Visual {
        TargetHud() { super("TargetHUD"); }
        @Override void hud(DrawContext ctx) { Hud.target(ctx); }
    }

    public static class DamageNumbers extends Visual {
        private final Map<Integer, Float> health = new HashMap<>();
        DamageNumbers() { super("DamageNums"); }
        @Override public void onTick() {
            for (var e : mc.world.getEntities()) {
                if (e == mc.player || !(e instanceof LivingEntity l) || e.squaredDistanceTo(mc.player) > 256) continue;
                Float old = health.put(e.getId(), l.getHealth());
                if (old != null && old - l.getHealth() > 0.05f) Hud.damage(e.getEyePos(), old - l.getHealth());
            }
        }
        @Override void hud(DrawContext ctx) { Hud.numbers(ctx); }
        @Override public void onDisable() { health.clear(); }
    }

    public static class TotemPops extends Visual {
        TotemPops() { super("TotemPops"); }
        @Override void hud(DrawContext ctx) { Hud.totem(ctx); }
    }

    public static class ViewModel extends Visual {
        ViewModel() { super("ViewModel"); }
    }

    public static class Sky extends Visual {
        public final long time;
        Sky(String name, long time) { super(name); this.time = time; }
        @Override public void onEnable() {
            for (Module m : ModuleManager.MODULES) if (m != this && m instanceof Sky) m.setEnabled(false);
        }
    }

    public static class ArmorAlert extends Visual {
        private boolean low;
        private int timer;
        ArmorAlert() { super("ArmorAlert"); }
        @Override public void onTick() {
            low = false;
            for (var slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                var s = mc.player.getEquippedStack(slot);
                if (s.isDamageable() && s.getMaxDamage() - s.getDamage() < s.getMaxDamage() * 0.2) low = true;
            }
            if (!low) timer = 0;
            else if (timer++ % 40 == 0) mc.player.playSound(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 1f, 1.6f);
        }
        @Override void hud(DrawContext ctx) {
            if (low) ctx.drawCenteredTextWithShadow(mc.textRenderer, "⚠ БРОНЯ ПОЧТИ СЛОМАНА ⚠", ctx.getScaledWindowWidth() / 2, 30, 0xFFFF3333);
        }
    }

    public static class Zoom extends Visual {
        private int fov;
        Zoom() { super("Zoom"); }
        @Override public void onEnable() {
            fov = mc.options.getFov().getValue();
            mc.options.getFov().setValue(30);
        }
        @Override public void onDisable() { mc.options.getFov().setValue(fov); }
    }

    public static class AutoSprint extends Visual {
        AutoSprint() { super("AutoSprint"); }
        @Override public void onTick() {
            if (mc.options.forwardKey.isPressed() && !mc.player.horizontalCollision && !mc.player.isSneaking()) mc.player.setSprinting(true);
        }
    }

    public static class Fullbright extends Visual {
        Fullbright() { super("Fullbright"); }
        @Override public void onTick() {
            mc.player.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 400, 0, false, false, false));
        }
        @Override public void onDisable() {
            if (mc.player != null) mc.player.removeStatusEffect(StatusEffects.NIGHT_VISION);
        }
    }

    // Переключатель для эффектов, которые работают через Mixin
    public static class Flag extends Visual {
        Flag(String name) { super(name); }
    }

    public static class KillEffects extends Visual {
        private LivingEntity victim;
        private Vec3d spot;
        private long hitTime, strike;
        KillEffects() { super("KillEffects"); }
        @Override public void onTick() {
            long now = System.currentTimeMillis();
            if (mc.options.attackKey.isPressed() && mc.targetedEntity instanceof LivingEntity l && l.isAlive()) {
                victim = l;
                hitTime = now;
            }
            if (victim == null) return;
            if (now - hitTime > 3000) { victim = null; return; }
            if (victim.getHealth() > 0) return;
            spot = victim.getEntityPos();
            strike = now;
            var r = mc.player.getRandom();
            for (int i = 0; i < 40; i++) {
                mc.particleManager.addParticle(ParticleTypes.END_ROD, spot.x, spot.y + 1, spot.z,
                    r.nextGaussian() * 0.15, r.nextGaussian() * 0.15, r.nextGaussian() * 0.15);
            }
            victim = null;
        }
        @Override void draw(float delta) {
            if (spot == null || System.currentTimeMillis() - strike > 400) return;
            Vec3d last = spot;
            for (int i = 1; i <= 10; i++) {
                Vec3d next = spot.add(Math.sin(i * 7.3) * 0.35, i * 0.8, Math.cos(i * 4.1) * 0.35);
                GizmoDrawing.line(last, next, 0xFFBBDDFF, 4f);
                last = next;
            }
        }
    }

    public static class ArmorHud extends Visual {
        ArmorHud() { super("ArmorHUD"); }
        @Override void hud(DrawContext ctx) {
            int x = ctx.getScaledWindowWidth() / 2 + 10, y = ctx.getScaledWindowHeight() - 66;
            for (var slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                var stack = mc.player.getEquippedStack(slot);
                if (stack.isEmpty()) continue;
                ctx.drawItem(stack, x + 2, y);
                if (stack.isDamageable()) {
                    int left = 100 * (stack.getMaxDamage() - stack.getDamage()) / stack.getMaxDamage();
                    ctx.drawCenteredTextWithShadow(mc.textRenderer, left + "%", x + 10, y - 9, left < 20 ? 0xFFFF4444 : 0xFFFFFFFF);
                }
                x += 24;
            }
        }
    }

    public static class Keystrokes extends Visual {
        Keystrokes() { super("Keystrokes"); }
        private void key(DrawContext ctx, int x, int y, int w, String label, boolean down) {
            ctx.fill(x, y, x + w, y + 18, down ? 0xC06D5BFF : 0x8011131F);
            ctx.drawCenteredTextWithShadow(mc.textRenderer, label, x + w / 2, y + 5, 0xFFFFFFFF);
        }
        @Override void hud(DrawContext ctx) {
            int x = 6, y = ctx.getScaledWindowHeight() - 96;
            var o = mc.options;
            key(ctx, x + 20, y, 18, "W", o.forwardKey.isPressed());
            key(ctx, x, y + 20, 18, "A", o.leftKey.isPressed());
            key(ctx, x + 20, y + 20, 18, "S", o.backKey.isPressed());
            key(ctx, x + 40, y + 20, 18, "D", o.rightKey.isPressed());
            key(ctx, x, y + 40, 28, "ЛКМ", o.attackKey.isPressed());
            key(ctx, x + 30, y + 40, 28, "ПКМ", o.useKey.isPressed());
            key(ctx, x, y + 60, 58, "Space", o.jumpKey.isPressed());
        }
    }

    public static class BlockOverlay extends Visual {
        BlockOverlay() { super("BlockOverlay"); }
        @Override void draw(float delta) {
            if (mc.crosshairTarget instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
                var shape = mc.world.getBlockState(hit.getBlockPos()).getOutlineShape(mc.world, hit.getBlockPos());
                if (shape.isEmpty()) return;
                var box = shape.getBoundingBox().offset(hit.getBlockPos()).expand(0.003);
                GizmoDrawing.box(box, DrawStyle.stroked(Hud.rainbow(0)));
            }
        }
    }
}
