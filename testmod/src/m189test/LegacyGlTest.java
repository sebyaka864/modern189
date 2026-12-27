package m189test;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.util.glu.GLU;
import org.lwjgl.util.glu.GLUtessellator;
import org.lwjgl.util.glu.GLUtessellatorCallbackAdapter;
import org.lwjgl.util.glu.Sphere;
import org.lwjgl.util.vector.Matrix4f;
import org.lwjgl.util.vector.Quaternion;
import org.lwjgl.util.vector.Vector4f;

/** LWJGL 2 calls that LWJGL 3 changed or left out, compiled against LWJGL 2 as mods are, drawn and read back. */
public final class LegacyGlTest {
    private LegacyGlTest() {}

    /** Without the game: in a window nobody sees. */
    public static void main(String[] args) throws ReflectiveOperationException {
        Class<?> glfw = Class.forName("org.lwjgl.glfw.GLFW");
        glfw.getMethod("glfwInit").invoke(null);
        glfw.getMethod("glfwWindowHint", int.class, int.class).invoke(null, 0x20004, 0);
        Object window = glfw.getMethod("glfwCreateWindow", int.class, int.class, CharSequence.class, long.class, long.class)
                .invoke(null, 64, 64, "check", 0L, 0L);
        glfw.getMethod("glfwMakeContextCurrent", long.class).invoke(null, window);
        Class.forName("org.lwjgl.opengl.GL").getMethod("createCapabilities").invoke(null);
        run();
    }

    static void run() {
        try {
            String wrong = "";
            GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
            GL11.glPushClientAttrib(GL11.GL_ALL_CLIENT_ATTRIB_BITS);
            GL11.glMatrixMode(GL11.GL_PROJECTION);
            GL11.glPushMatrix();
            GL11.glLoadIdentity();
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            GL11.glPushMatrix();
            GL11.glLoadIdentity();
            GL11.glViewport(0, 0, 64, 64);
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_FOG);
            GL11.glClearColor(0, 0, 0, 1);

            GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
            FloatBuffer quad = BufferUtils.createFloatBuffer(9);
            // The first value is skipped by the buffer's position.
            quad.put(new float[] {7, -1, -1, 1, -1, 1, 1, -1, 1}).flip();
            quad.position(1);
            ByteBuffer red = BufferUtils.createByteBuffer(16);
            for (int i = 0; i < 4; i++) {
                red.put((byte) 255).put((byte) 0).put((byte) 0).put((byte) 255);
            }
            red.flip();
            ByteBuffer order = BufferUtils.createByteBuffer(4);
            order.put(new byte[] {0, 1, 2, 3}).flip();
            GL11.glEnableClientState(GL11.GL_VERTEX_ARRAY);
            GL11.glEnableClientState(GL11.GL_COLOR_ARRAY);
            GL11.glVertexPointer(2, 0, quad);
            GL11.glColorPointer(4, true, 0, red);
            GL11.glDrawElements(GL11.GL_QUADS, 4, GL11.GL_UNSIGNED_BYTE, order);
            GL11.glDisableClientState(GL11.GL_COLOR_ARRAY);
            wrong += pixel(32, 32) == 0xFF0000 && pixel(2, 2) == 0xFF0000 ? "" : " arrays";

            GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
            GL11.glColor4f(0, 1, 0, 1);
            new Sphere().draw(0.5f, 16, 16);
            wrong += pixel(32, 32) == 0x00FF00 && pixel(2, 2) == 0 ? "" : " sphere";

            GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
            GL11.glColor4f(0, 0, 1, 1);
            GLUtessellator tess = GLU.gluNewTess();
            GLUtessellatorCallbackAdapter draw = new GLUtessellatorCallbackAdapter() {
                @Override
                public void begin(int type) {
                    GL11.glBegin(type);
                }

                @Override
                public void vertex(Object data) {
                    GL11.glVertex2d(((double[]) data)[0], ((double[]) data)[1]);
                }

                @Override
                public void end() {
                    GL11.glEnd();
                }
            };
            tess.gluTessCallback(GLU.GLU_TESS_BEGIN, draw);
            tess.gluTessCallback(GLU.GLU_TESS_VERTEX, draw);
            tess.gluTessCallback(GLU.GLU_TESS_END, draw);
            tess.gluTessBeginPolygon(null);
            tess.gluTessBeginContour();
            for (double[] v : new double[][] {{-0.9, -0.9, 0}, {0.9, -0.9, 0}, {0.9, 0.9, 0}, {0, -0.5, 0}, {-0.9, 0.9, 0}}) {
                tess.gluTessVertex(v, 0, v);
            }
            tess.gluTessEndContour();
            tess.gluTessEndPolygon();
            wrong += pixel(32, 6) == 0x0000FF && pixel(32, 50) == 0 ? "" : " tessellator";

            int program = GL20.glCreateProgram(), shader = GL20.glCreateShader(GL20.GL_VERTEX_SHADER);
            GL20.glShaderSource(shader, "uniform vec3 place; attribute vec4 at; void main() { gl_Position = at + vec4(place, 0.0); }");
            GL20.glCompileShader(shader);
            GL20.glAttachShader(program, shader);
            GL20.glLinkProgram(program);
            IntBuffer sizeType = BufferUtils.createIntBuffer(2);
            wrong += GL20.glGetShader(shader, GL20.GL_COMPILE_STATUS) == 1 && GL20.glGetProgram(program, GL20.GL_LINK_STATUS) == 1
                    && "place".equals(GL20.glGetActiveUniform(program, 0, 64, sizeType)) && sizeType.get(0) == 1
                    && sizeType.get(1) == GL20.GL_FLOAT_VEC3 && "at".equals(GL20.glGetActiveAttrib(program, 0, 64))
                    && GL20.glGetActiveAttribType(program, 0) == GL20.GL_FLOAT_VEC4 ? "" : " shader";
            GL20.glDeleteShader(shader);
            GL20.glDeleteProgram(program);

            Quaternion half = new Quaternion();
            half.setFromAxisAngle(new Vector4f(0, 1, 0, (float) Math.PI));
            Matrix4f identity = new Matrix4f();
            Quaternion none = Quaternion.setFromMatrix(identity, new Quaternion());
            wrong += Math.abs(half.y - 1) < 1e-6 && none.w == 1 && new org.lwjgl.util.Color(1, 2, 3).getBlue() == 3 ? "" : " util";

            GL11.glMatrixMode(GL11.GL_PROJECTION);
            GL11.glPopMatrix();
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            GL11.glPopMatrix();
            GL11.glPopClientAttrib();
            GL11.glPopAttrib();
            int error = GL11.glGetError();
            System.out.println("[m189test] RESULT lwjgl2-calls " + (wrong.isEmpty() && error == 0 ? "PASS" : "FAIL wrong:" + wrong) + ", GL error " + error);
        } catch (Throwable t) {
            System.out.println("[m189test] RESULT lwjgl2-calls FAIL " + t);
            t.printStackTrace();
        }
    }

    private static int pixel(int x, int y) {
        ByteBuffer rgb = BufferUtils.createByteBuffer(4);
        GL11.glReadPixels(x, y, 1, 1, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, rgb);
        return (rgb.get(0) & 255) << 16 | (rgb.get(1) & 255) << 8 | rgb.get(2) & 255;
    }
}
