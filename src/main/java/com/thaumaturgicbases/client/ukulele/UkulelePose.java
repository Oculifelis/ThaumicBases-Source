package com.thaumaturgicbases.client.ukulele;

import org.joml.Matrix3f;
import org.joml.Vector3f;

/**
 * Where the ukulele, its charm and both arms are at one moment of playing, in model pixels with the body at the origin
 * (y down, z backwards). The strumming hand crosses the strings on every note and the other hand slides between frets.
 */
public final class UkulelePose {
    /** Size of the ukulele model against the player. */
    public static final float SCALE = 0.95F;
    /** Number of ways to hold it. */
    public static final int HOLDS = 3;

    private static final float[] FRETS = {12.2F, 13.6F, 12.0F, 14.0F};

    /** s: where the strings are struck, d: neck direction, n: soundboard facing, rt / lt: where the hands go on the ukulele, r / l: fixed arm directions. */
    private record Hold(Vector3f s, Vector3f d, Vector3f n, Vector3f rt, Vector3f lt, float rightTwist, float leftTwist,
                        float rightOut, float rightForward, float leftOut, float leftForward, Vector3f r, Vector3f l) {
    }

    /** Standing, lifted, low; then the same three as seen in first person. */
    private static final Hold[] ALL = {
            new Hold(v(-1.1003F, 8.0341F, -8.8772F), v(0.8979F, -0.3737F, -0.2325F), v(-0.2886F, -1.0771F, -0.8166F),
                    v(5.1002F, -0.2013F, -4.9957F), v(12.8281F, 0.484F, 2.3149F), 0.1376F, -0.4742F,
                    0.5782F, 1.1894F, 0.7662F, 0.1384F, null, null),
            new Hold(v(-1.5162F, 8.813F, -8.6102F), v(0.625F, -0.7594F, -0.1808F), v(-0.5762F, -0.4265F, -0.3837F),
                    v(6.8729F, -0.3998F, -5.1658F), v(12.5475F, 1.3306F, 1.4271F), 0.1433F, -0.7814F,
                    0.4135F, 1.3476F, 0.7592F, 0.732F, null, null),
            new Hold(v(-2.4753F, 9.2489F, -8.443F), v(0.9361F, -0.2684F, -0.2275F), v(-0.1381F, -1.0652F, -0.9992F),
                    v(5.0933F, -0.7032F, -4.5824F), v(14.0211F, 0.4757F, 2.3349F), 0.2627F, -0.3859F,
                    0.5362F, 0.9815F, 1.0588F, 0.544F, null, null),
            new Hold(v(-0.6159F, 0.0112F, -17.8349F), v(0.9424F, -0.325F, -0.079F), v(-0.139F, -1.1415F, 0.7807F),
                    v(6.1712F, -0.0456F, -4.4104F), v(13.6671F, 1.9341F, 2.0737F), -0.2066F, 0.0434F,
                    0, 0, 0, 0, v(0.8322F, -0.3122F, -0.4582F), v(-0.4008F, -0.7693F, -0.4975F)),
            new Hold(v(-0.6855F, 0.4092F, -17.889F), v(0.7148F, -0.6487F, -0.2613F), v(0.0127F, -0.8016F, 0.7504F),
                    v(6.9778F, 0.0543F, -4.9006F), v(13.6907F, 3.3122F, 1.6164F), 0.003F, 0.3469F,
                    0, 0, 0, 0, v(0.8527F, -0.298F, -0.429F), v(-0.6238F, -0.7243F, -0.2937F)),
            new Hold(v(-0.7579F, -0.0323F, -17.5133F), v(0.9973F, -0.0687F, -0.0251F), v(0.047F, -0.994F, 0.6458F),
                    v(6.4811F, -0.3986F, -4.7364F), v(14.0672F, 2.0458F, 1.9429F), -0.032F, -0.0364F,
                    0, 0, 0, 0, v(0.8433F, -0.281F, -0.4581F), v(-0.3265F, -0.784F, -0.528F))
    };

    public final Matrix3f uke = new Matrix3f();
    public final Vector3f ukePos = new Vector3f();
    public final Matrix3f charm = new Matrix3f();
    public final Vector3f charmPos = new Vector3f();
    public final Matrix3f right = new Matrix3f();
    public final Vector3f rightPos = new Vector3f();
    public final Matrix3f left = new Matrix3f();
    public final Vector3f leftPos = new Vector3f();
    public final float nod;

    /**
     * @param hold        0 to {@link #HOLDS} - 1
     * @param firstPerson the first person version of the hold, with the eye at (0, -4, 0)
     * @param ticks       ticks of playing so far
     * @param noteDelay   ticks between two notes
     * @param slim        slim player arms
     * @param mirror      left-handed player
     */
    public UkulelePose(int hold, boolean firstPerson, float ticks, int noteDelay, boolean slim, boolean mirror) {
        int beat = Math.max(1, noteDelay);
        while (beat < 4) beat *= 2;
        Hold h = ALL[hold + (firstPerson ? HOLDS : 0)];

        Vector3f x = new Vector3f(h.d).normalize();
        Vector3f z = new Vector3f(x).mul(h.n.dot(x)).sub(h.n).normalize();
        uke.setColumn(0, x).setColumn(1, new Vector3f(z).cross(x)).setColumn(2, z);
        uke.transform(new Vector3f(7, 0, -1.8F).mul(SCALE), ukePos).negate().add(h.s);

        charm.rotationZ(0.22F * swing(ticks - 1.5F, beat)).rotateY((float) Math.toRadians(-18));
        charmPos.set(on(1, 3.6F, -0.6F));
        nod = 0.10F + 0.05F * (float) Math.cos(2 * Math.PI * ticks / beat);

        float strum = swing(ticks, beat);
        // the near hand stays on the top edge so the soundboard is in view
        if (firstPerson) strum = -0.45F + 0.55F * strum;
        Vector3f rightHand = on(h.rt.x, h.rt.y - 1.3F * strum, h.rt.z);
        Vector3f leftHand = on(h.lt.x + fret(ticks, beat) - 13, h.lt.y, h.lt.z);
        float reach = slim ? 0.5F : 1;
        arm(right, rightPos, -1, reach, rightHand, h.rightTwist, h.rightOut, h.rightForward,
                h.r == null ? null : new Vector3f(h.r.x, h.r.y + 0.08F * strum, h.r.z).normalize());
        arm(left, leftPos, 1, reach, leftHand, h.leftTwist, h.leftOut, h.leftForward, h.l == null ? null : new Vector3f(h.l).normalize());

        if (mirror) {
            mirror(uke, ukePos);
            mirror(charm, charmPos);
            mirror(right, rightPos);
            mirror(left, leftPos);
            // the mirrored ukulele turns over so the neck points the other way and the soundboard still faces out
            uke.scale(-1, 1, 1).scale(1, -1, 1);
            Matrix3f m = new Matrix3f(right);
            right.set(left);
            left.set(m);
            Vector3f p = new Vector3f(rightPos);
            rightPos.set(leftPos);
            leftPos.set(p);
        }
    }

    /** From one side of the strings (-1) to the other (1), across them on each note, down and up in turn. */
    private static float swing(float ticks, int beat) {
        int note = Math.round(ticks / beat);
        float d = (ticks - note * beat) / Math.min(beat / 2.0F, 4.0F);
        float s = (float) Math.sin(Math.PI / 2 * Math.clamp(d, -1.0F, 1.0F));
        return (note & 1) == 0 ? s : -s;
    }

    /** Fret the left hand is on, sliding to the next one at the end of each beat. */
    private static float fret(float ticks, int beat) {
        int k = (int) Math.floor(ticks / beat);
        float f = Math.max(0, (ticks / beat - k - 0.6F) / 0.4F);
        float a = FRETS[k & 3], b = FRETS[k + 1 & 3];
        return a + (b - a) * f * f * (3 - 2 * f);
    }

    /** A point of the ukulele model in body space. */
    private Vector3f on(float x, float y, float z) {
        return uke.transform(new Vector3f(x, y, z).mul(SCALE)).add(ukePos);
    }

    private static void arm(Matrix3f rot, Vector3f pivot, int side, float reach, Vector3f target, float twist, float out, float forward, Vector3f fixed) {
        Vector3f hand = new Vector3f(side * reach, 9.6F, 0);
        if (fixed != null) {
            aim(rot, fixed, twist);
            pivot.set(target).sub(rot.transform(hand));
            return;
        }
        pivot.set(side * (5 + out), 2, -forward);
        Vector3f d = new Vector3f(target).sub(pivot).normalize();
        Vector3f o = new Vector3f();
        for (int i = 0; i < 10; i++) {
            aim(rot, d, twist);
            d.set(target).sub(pivot).sub(rot.transform(o.set(hand.x, 0, 0))).normalize();
        }
        // the arm is a fixed length, so the shoulder gives a little
        Vector3f along = rot.getColumn(1, new Vector3f());
        float gap = new Vector3f(target).sub(pivot).sub(rot.transform(hand)).dot(along);
        pivot.add(along.mul(Math.clamp(gap, -1.2F, 1.5F)));
    }

    private static void aim(Matrix3f rot, Vector3f d, float twist) {
        rot.rotationY((float) Math.atan2(-d.x, -d.z)).rotateX((float) -Math.acos(Math.clamp(d.y, -1.0F, 1.0F))).rotateY(twist);
    }

    /** Mirrors a rotation and a point left to right. */
    private static void mirror(Matrix3f m, Vector3f p) {
        p.x = -p.x;
        m.m01 = -m.m01;
        m.m02 = -m.m02;
        m.m10 = -m.m10;
        m.m20 = -m.m20;
    }

    private static Vector3f v(float x, float y, float z) {
        return new Vector3f(x, y, z);
    }
}
