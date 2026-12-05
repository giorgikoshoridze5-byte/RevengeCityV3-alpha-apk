package com.example.engine

import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Interleaved vertex layout:
 * 3 floats pos + 3 floats normal + 4 floats rgba + 1 float emissive = 11 floats (44 bytes per vertex)
 */
class GpuMesh(
    private val vaoId: Int,
    private val vboId: Int,
    private val iboId: Int,
    private val indexCount: Int
) {
    fun draw() {
        GLES30.glBindVertexArray(vaoId)
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, indexCount, GLES30.GL_UNSIGNED_INT, 0)
        GLES30.glBindVertexArray(0)
    }

    fun release() {
        GLES30.glDeleteVertexArrays(1, intArrayOf(vaoId), 0)
        GLES30.glDeleteBuffers(2, intArrayOf(vboId, iboId), 0)
    }
}

class MeshBuilder {
    private val vertices = ArrayList<Float>(1536)
    private val indices = ArrayList<Int>(1536)
    private var vertexCount = 0

    fun addBox(
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float, a: Float = 1f,
        emissive: Float = 0f
    ) {
        val hx = sx * 0.5f
        val hy = sy * 0.5f
        val hz = sz * 0.5f

        // +Z Front
        addQuad(
            cx - hx, cy - hy, cz + hz,
            cx + hx, cy - hy, cz + hz,
            cx + hx, cy + hy, cz + hz,
            cx - hx, cy + hy, cz + hz,
            0f, 0f, 1f, r, g, b, a, emissive
        )
        // -Z Back
        addQuad(
            cx + hx, cy - hy, cz - hz,
            cx - hx, cy - hy, cz - hz,
            cx - hx, cy + hy, cz - hz,
            cx + hx, cy + hy, cz - hz,
            0f, 0f, -1f, r, g, b, a, emissive
        )
        // +X Right
        addQuad(
            cx + hx, cy - hy, cz + hz,
            cx + hx, cy - hy, cz - hz,
            cx + hx, cy + hy, cz - hz,
            cx + hx, cy + hy, cz + hz,
            1f, 0f, 0f, r * 0.94f, g * 0.94f, b * 0.94f, a, emissive
        )
        // -X Left
        addQuad(
            cx - hx, cy - hy, cz - hz,
            cx - hx, cy - hy, cz + hz,
            cx - hx, cy + hy, cz + hz,
            cx - hx, cy + hy, cz - hz,
            -1f, 0f, 0f, r * 0.94f, g * 0.94f, b * 0.94f, a, emissive
        )
        // +Y Top
        addQuad(
            cx - hx, cy + hy, cz + hz,
            cx + hx, cy + hy, cz + hz,
            cx + hx, cy + hy, cz - hz,
            cx - hx, cy + hy, cz - hz,
            0f, 1f, 0f, r, g, b, a, emissive
        )
        // -Y Bottom
        addQuad(
            cx - hx, cy - hy, cz - hz,
            cx + hx, cy - hy, cz - hz,
            cx + hx, cy - hy, cz + hz,
            cx - hx, cy - hy, cz + hz,
            0f, -1f, 0f, r * 0.75f, g * 0.75f, b * 0.75f, a, emissive
        )
    }

    /**
     * Tapered vertical frustum box (wider top or bottom) for anatomical torso, limbs, and foliage.
     */
    fun addTaperedBox(
        cx: Float, cy: Float, cz: Float,
        topW: Float, botW: Float,
        height: Float,
        topD: Float, botD: Float,
        r: Float, g: Float, b: Float,
        emissive: Float = 0f
    ) {
        val hty = cy + height * 0.5f
        val hby = cy - height * 0.5f
        val htw = topW * 0.5f
        val hbw = botW * 0.5f
        val htd = topD * 0.5f
        val hbd = botD * 0.5f

        // +Z Front
        addQuad(
            cx - hbw, hby, cz + hbd,
            cx + hbw, hby, cz + hbd,
            cx + htw, hty, cz + htd,
            cx - htw, hty, cz + htd,
            0f, 0.1f, 0.99f, r, g, b, 1f, emissive
        )
        // -Z Back
        addQuad(
            cx + hbw, hby, cz - hbd,
            cx - hbw, hby, cz - hbd,
            cx - htw, hty, cz - htd,
            cx + htw, hty, cz - htd,
            0f, 0.1f, -0.99f, r * 0.94f, g * 0.94f, b * 0.94f, 1f, emissive
        )
        // +X Right
        addQuad(
            cx + hbw, hby, cz + hbd,
            cx + hbw, hby, cz - hbd,
            cx + htw, hty, cz - htd,
            cx + htw, hty, cz + htd,
            0.98f, 0.12f, 0f, r * 0.92f, g * 0.92f, b * 0.92f, 1f, emissive
        )
        // -X Left
        addQuad(
            cx - hbw, hby, cz - hbd,
            cx - hbw, hby, cz + hbd,
            cx - htw, hty, cz + htd,
            cx - htw, hty, cz - htd,
            -0.98f, 0.12f, 0f, r * 0.92f, g * 0.92f, b * 0.92f, 1f, emissive
        )
        // Top
        addQuad(
            cx - htw, hty, cz + htd,
            cx + htw, hty, cz + htd,
            cx + htw, hty, cz - htd,
            cx - htw, hty, cz - htd,
            0f, 1f, 0f, r * 1.03f, g * 1.03f, b * 1.03f, 1f, emissive
        )
        // Bottom
        addQuad(
            cx - hbw, hby, cz - hbd,
            cx + hbw, hby, cz - hbd,
            cx + hbw, hby, cz + hbd,
            cx - hbw, hby, cz + hbd,
            0f, -1f, 0f, r * 0.78f, g * 0.78f, b * 0.78f, 1f, emissive
        )
    }

    /**
     * Smooth low-poly UV sphere/ellipsoid for realistic craniums, lush tree canopies, sun/moon.
     */
    fun addEllipsoid(
        cx: Float, cy: Float, cz: Float,
        rx: Float, ry: Float, rz: Float,
        stacks: Int, slices: Int,
        r: Float, g: Float, b: Float,
        emissive: Float = 0f
    ) {
        for (i in 0 until stacks) {
            val phi0 = Math.PI * i / stacks
            val phi1 = Math.PI * (i + 1) / stacks
            val y0 = cos(phi0).toFloat()
            val y1 = cos(phi1).toFloat()
            val r0 = sin(phi0).toFloat()
            val r1 = sin(phi1).toFloat()

            for (j in 0 until slices) {
                val th0 = 2.0 * Math.PI * j / slices
                val th1 = 2.0 * Math.PI * (j + 1) / slices
                val c0 = cos(th0).toFloat()
                val s0 = sin(th0).toFloat()
                val c1 = cos(th1).toFloat()
                val s1 = sin(th1).toFloat()

                val p00x = cx + rx * r0 * c0; val p00y = cy + ry * y0; val p00z = cz + rz * r0 * s0
                val p01x = cx + rx * r0 * c1; val p01y = cy + ry * y0; val p01z = cz + rz * r0 * s1
                val p10x = cx + rx * r1 * c0; val p10y = cy + ry * y1; val p10z = cz + rz * r1 * s0
                val p11x = cx + rx * r1 * c1; val p11y = cy + ry * y1; val p11z = cz + rz * r1 * s1

                val nx = ((r0 + r1) * 0.5f) * ((c0 + c1) * 0.5f)
                val ny = (y0 + y1) * 0.5f
                val nz = ((r0 + r1) * 0.5f) * ((s0 + s1) * 0.5f)
                val nLen = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(0.001f)

                addQuad(
                    p00x, p00y, p00z,
                    p01x, p01y, p01z,
                    p11x, p11y, p11z,
                    p10x, p10y, p10z,
                    nx / nLen, ny / nLen, nz / nLen,
                    r, g, b, 1f, emissive
                )
            }
        }
    }

    fun addWedgeRamp(
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float,
        stripeR: Float, stripeG: Float, stripeB: Float
    ) {
        val hx = sx * 0.5f
        val hz = sz * 0.5f
        val y0 = cy
        val y1 = cy + sy

        val ny = hz
        val nz = -sy
        val nLen = sqrt(ny * ny + nz * nz)
        // Outward CCW winding facing +Y / -Z
        addQuad(
            cx - hx, y0, cz - hz,
            cx - hx, y1, cz + hz,
            cx + hx, y1, cz + hz,
            cx + hx, y0, cz - hz,
            0f, ny / nLen, nz / nLen, r, g, b, 1f, 0f
        )
        addQuad(
            cx - hx * 0.4f, y0 + 0.04f, cz - hz * 0.85f,
            cx - hx * 0.4f, y1 + 0.04f, cz + hz * 0.92f,
            cx + hx * 0.4f, y1 + 0.04f, cz + hz * 0.92f,
            cx + hx * 0.4f, y0 + 0.04f, cz - hz * 0.85f,
            0f, ny / nLen, nz / nLen, stripeR, stripeG, stripeB, 1f, 0.9f
        )
        // Back vertical wall (+Z)
        addQuad(
            cx - hx, y0, cz + hz,
            cx + hx, y0, cz + hz,
            cx + hx, y1, cz + hz,
            cx - hx, y1, cz + hz,
            0f, 0f, 1f, r * 0.8f, g * 0.8f, b * 0.8f, 1f, 0f
        )
        // +X and -X triangular side walls (CCW outward)
        addTri(cx + hx, y0, cz - hz, cx + hx, y1, cz + hz, cx + hx, y0, cz + hz, 1f, 0f, 0f, r * 0.85f, g * 0.85f, b * 0.85f, 1f, 0f)
        addTri(cx - hx, y0, cz + hz, cx - hx, y1, cz + hz, cx - hx, y0, cz - hz, -1f, 0f, 0f, r * 0.85f, g * 0.85f, b * 0.85f, 1f, 0f)
    }

    fun addCylinder(
        cx: Float, cy: Float, cz: Float,
        radius: Float, height: Float, segments: Int,
        r: Float, g: Float, b: Float,
        emissive: Float = 0f,
        axisX: Boolean = false,
        axisZ: Boolean = false
    ) {
        addTaperedCylinder(cx, cy, cz, radius, radius, height, segments, r, g, b, emissive, axisX, axisZ)
    }

    fun addTaperedCylinder(
        cx: Float, cy: Float, cz: Float,
        topRadius: Float, botRadius: Float,
        height: Float, segments: Int,
        r: Float, g: Float, b: Float,
        emissive: Float = 0f,
        axisX: Boolean = false,
        axisZ: Boolean = false
    ) {
        val halfH = height * 0.5f
        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * (Math.PI * 2.0).toFloat()
            val a1 = ((i + 1).toFloat() / segments) * (Math.PI * 2.0).toFloat()
            val c0 = cos(a0)
            val s0 = sin(a0)
            val c1 = cos(a1)
            val s1 = sin(a1)
            if (axisX) {
                addQuad(
                    cx - halfH, cy + c0 * botRadius, cz + s0 * botRadius,
                    cx - halfH, cy + c1 * botRadius, cz + s1 * botRadius,
                    cx + halfH, cy + c1 * topRadius, cz + s1 * topRadius,
                    cx + halfH, cy + c0 * topRadius, cz + s0 * topRadius,
                    0f, (c0 + c1) * 0.5f, (s0 + s1) * 0.5f,
                    r, g, b, 1f, emissive
                )
                addTri(
                    cx + halfH, cy, cz,
                    cx + halfH, cy + c0 * topRadius, cz + s0 * topRadius,
                    cx + halfH, cy + c1 * topRadius, cz + s1 * topRadius,
                    1f, 0f, 0f, r * 1.08f, g * 1.08f, b * 1.08f, 1f, emissive
                )
                addTri(
                    cx - halfH, cy, cz,
                    cx - halfH, cy + c1 * botRadius, cz + s1 * botRadius,
                    cx - halfH, cy + c0 * botRadius, cz + s0 * botRadius,
                    -1f, 0f, 0f, r * 1.08f, g * 1.08f, b * 1.08f, 1f, emissive
                )
            } else if (axisZ) {
                addQuad(
                    cx + c0 * botRadius, cy + s0 * botRadius, cz - halfH,
                    cx + c1 * botRadius, cy + s1 * botRadius, cz - halfH,
                    cx + c1 * topRadius, cy + s1 * topRadius, cz + halfH,
                    cx + c0 * topRadius, cy + s0 * topRadius, cz + halfH,
                    (c0 + c1) * 0.5f, (s0 + s1) * 0.5f, 0f,
                    r, g, b, 1f, emissive
                )
                addTri(
                    cx, cy, cz + halfH,
                    cx + c0 * topRadius, cy + s0 * topRadius, cz + halfH,
                    cx + c1 * topRadius, cy + s1 * topRadius, cz + halfH,
                    0f, 0f, 1f, r * 1.08f, g * 1.08f, b * 1.08f, 1f, emissive
                )
                addTri(
                    cx, cy, cz - halfH,
                    cx + c1 * botRadius, cy + s1 * botRadius, cz - halfH,
                    cx + c0 * botRadius, cy + s0 * botRadius, cz - halfH,
                    0f, 0f, -1f, r * 1.08f, g * 1.08f, b * 1.08f, 1f, emissive
                )
            } else {
                addQuad(
                    cx + c0 * botRadius, cy - halfH, cz + s0 * botRadius,
                    cx + c0 * topRadius, cy + halfH, cz + s0 * topRadius,
                    cx + c1 * topRadius, cy + halfH, cz + s1 * topRadius,
                    cx + c1 * botRadius, cy - halfH, cz + s1 * botRadius,
                    (c0 + c1) * 0.5f, 0f, (s0 + s1) * 0.5f,
                    r, g, b, 1f, emissive
                )
                addTri(
                    cx, cy + halfH, cz,
                    cx + c1 * topRadius, cy + halfH, cz + s1 * topRadius,
                    cx + c0 * topRadius, cy + halfH, cz + s0 * topRadius,
                    0f, 1f, 0f, r, g, b, 1f, emissive
                )
                addTri(
                    cx, cy - halfH, cz,
                    cx + c0 * botRadius, cy - halfH, cz + s0 * botRadius,
                    cx + c1 * botRadius, cy - halfH, cz + s1 * botRadius,
                    0f, -1f, 0f, r * 0.8f, g * 0.8f, b * 0.8f, 1f, emissive
                )
            }
        }
    }

    fun addQuad(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float, a: Float, emissive: Float
    ) {
        val base = vertexCount
        pushVertex(x0, y0, z0, nx, ny, nz, r, g, b, a, emissive)
        pushVertex(x1, y1, z1, nx, ny, nz, r, g, b, a, emissive)
        pushVertex(x2, y2, z2, nx, ny, nz, r, g, b, a, emissive)
        pushVertex(x3, y3, z3, nx, ny, nz, r, g, b, a, emissive)
        indices.add(base)
        indices.add(base + 1)
        indices.add(base + 2)
        indices.add(base)
        indices.add(base + 2)
        indices.add(base + 3)
    }

    fun addTri(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float, a: Float, emissive: Float
    ) {
        val base = vertexCount
        pushVertex(x0, y0, z0, nx, ny, nz, r, g, b, a, emissive)
        pushVertex(x1, y1, z1, nx, ny, nz, r, g, b, a, emissive)
        pushVertex(x2, y2, z2, nx, ny, nz, r, g, b, a, emissive)
        indices.add(base)
        indices.add(base + 1)
        indices.add(base + 2)
    }

    private fun pushVertex(
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float, a: Float, emissive: Float
    ) {
        vertices.add(x); vertices.add(y); vertices.add(z)
        vertices.add(nx); vertices.add(ny); vertices.add(nz)
        vertices.add(r); vertices.add(g); vertices.add(b); vertices.add(a)
        vertices.add(emissive)
        vertexCount++
    }

    fun upload(): GpuMesh {
        val vArray = vertices.toFloatArray()
        val iArray = indices.toIntArray()

        val vboBuffer = ByteBuffer.allocateDirect(vArray.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .put(vArray)
        vboBuffer.position(0)

        val iboBuffer = ByteBuffer.allocateDirect(iArray.size * 4)
            .order(ByteOrder.nativeOrder())
            .asIntBuffer()
            .put(iArray)
        iboBuffer.position(0)

        val vao = IntArray(1)
        val buffers = IntArray(2)
        GLES30.glGenVertexArrays(1, vao, 0)
        GLES30.glGenBuffers(2, buffers, 0)

        GLES30.glBindVertexArray(vao[0])
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, buffers[0])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, vArray.size * 4, vboBuffer, GLES30.GL_STATIC_DRAW)

        val stride = 11 * 4
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 3 * 4)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 4, GLES30.GL_FLOAT, false, stride, 6 * 4)
        GLES30.glEnableVertexAttribArray(3)
        GLES30.glVertexAttribPointer(3, 1, GLES30.GL_FLOAT, false, stride, 10 * 4)

        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, buffers[1])
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, iArray.size * 4, iboBuffer, GLES30.GL_STATIC_DRAW)

        GLES30.glBindVertexArray(0)
        return GpuMesh(vao[0], buffers[0], buffers[1], iArray.size)
    }
}

object MeshFactory {

    fun buildUnitCube(): GpuMesh {
        val mb = MeshBuilder()
        mb.addBox(0f, 0f, 0f, 1f, 1f, 1f, 1f, 1f, 1f)
        return mb.upload()
    }

    fun buildCelestialDisc(): GpuMesh {
        val mb = MeshBuilder()
        mb.addEllipsoid(0f, 0f, 0f, 1f, 1f, 1f, 8, 12, 1f, 1f, 1f, emissive = 2.4f)
        return mb.upload()
    }

    fun buildSkyDome(): GpuMesh {
        val mb = MeshBuilder()
        val segs = 24
        val rad = 540f
        val topY = 240f
        val botY = -14f
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * 6.28318f
            val a1 = ((i + 1).toFloat() / segs) * 6.28318f
            val x0 = cos(a0) * rad
            val z0 = sin(a0) * rad
            val x1 = cos(a1) * rad
            val z1 = sin(a1) * rad
            mb.addQuad(
                x0, botY, z0,
                x1, botY, z1,
                x1, topY, z1,
                x0, topY, z0,
                0f, 1f, 0f,
                0.95f, 0.56f, 0.48f, 1f, 0.85f
            )
            mb.addTri(
                0f, topY + 55f, 0f,
                x0, topY, z0,
                x1, topY, z1,
                0f, -1f, 0f,
                0.18f, 0.34f, 0.62f, 1f, 0.72f
            )
        }
        return mb.upload()
    }

    fun buildGroundTile(size: Float, r: Float, g: Float, b: Float): GpuMesh {
        val mb = MeshBuilder()
        val h = size * 0.5f
        mb.addQuad(-h, 0f, h, h, 0f, h, h, 0f, -h, -h, 0f, -h, 0f, 1f, 0f, r, g, b, 1f, 0f)
        return mb.upload()
    }

    fun buildSkyscraper(floors: Int, neonR: Float, neonG: Float, neonB: Float): GpuMesh {
        val mb = MeshBuilder()
        val floorH = 3.2f
        val totalH = floors * floorH
        val w = 13.2f
        val d = 13.2f
        // Lower podium lobby & illuminated arcade glass
        mb.addBox(0f, 2.2f, 0f, w + 1.8f, 4.4f, d + 1.8f, 0.11f, 0.13f, 0.17f)
        mb.addBox(0f, 2.0f, (d + 1.84f) * 0.5f, w * 0.58f, 2.8f, 0.12f, 0.95f, 0.86f, 0.62f, 1f, 0.95f)
        mb.addBox(0f, 2.0f, -(d + 1.84f) * 0.5f, w * 0.58f, 2.8f, 0.12f, 0.95f, 0.86f, 0.62f, 1f, 0.95f)

        // Main curtain-wall shaft + architectural corner pilasters
        val mainH = totalH * 0.78f
        mb.addBox(0f, 4.4f + mainH * 0.5f, 0f, w, mainH, d, 0.15f, 0.18f, 0.24f)
        val cornerOff = w * 0.5f
        for (cx in listOf(-cornerOff, cornerOff)) {
            for (cz in listOf(-cornerOff, cornerOff)) {
                mb.addBox(cx, totalH * 0.42f, cz, 0.75f, totalH * 0.84f, 0.75f, 0.09f, 0.11f, 0.14f)
            }
        }

        // Upper architectural setback tier
        val upperH = totalH * 0.24f
        mb.addBox(0f, 4.4f + mainH + upperH * 0.5f, 0f, w * 0.76f, upperH, d * 0.76f, 0.13f, 0.16f, 0.22f)

        for (f in 2 until floors step 2) {
            val wy = f * floorH + 1.6f
            val span = if (wy > 4.4f + mainH) 0.66f else 0.84f
            val halfSpan = if (wy > 4.4f + mainH) (d * 0.38f + 0.04f) else (d * 0.5f + 0.04f)
            mb.addBox(0f, wy, halfSpan, w * span, 0.42f, 0.08f, neonR, neonG, neonB, 1f, 0.9f)
            mb.addBox(0f, wy, -halfSpan, w * span, 0.42f, 0.08f, neonR, neonG, neonB, 1f, 0.9f)
            mb.addBox(halfSpan, wy, 0f, 0.08f, 0.42f, d * span, neonR * 0.85f, neonG * 0.85f, neonB, 1f, 0.7f)
            mb.addBox(-halfSpan, wy, 0f, 0.08f, 0.42f, d * span, neonR * 0.85f, neonG * 0.85f, neonB, 1f, 0.7f)
        }
        // Rooftop mechanical crown, neon halo & twin spire antennas
        val roofY = 4.4f + mainH + upperH
        mb.addBox(0f, roofY + 0.65f, 0f, w * 0.56f, 1.3f, d * 0.56f, 0.09f, 0.11f, 0.15f)
        mb.addBox(0f, roofY + 1.45f, 0f, w * 0.52f, 0.32f, d * 0.52f, neonR, neonG, neonB, 1f, 1.55f)
        mb.addCylinder(-1.4f, roofY + 4.4f, 0f, 0.12f, 6.0f, 6, 0.32f, 0.35f, 0.40f)
        mb.addCylinder(1.4f, roofY + 3.2f, 0f, 0.10f, 3.6f, 6, 0.32f, 0.35f, 0.40f)
        mb.addBox(-1.4f, roofY + 7.45f, 0f, 0.28f, 0.28f, 0.28f, 1.0f, 0.16f, 0.22f, 1f, 2.0f)
        return mb.upload()
    }

    fun buildIndustrialWarehouse(): GpuMesh {
        val mb = MeshBuilder()
        mb.addBox(0f, 4.2f, 0f, 18f, 8.4f, 14f, 0.24f, 0.22f, 0.20f)
        mb.addBox(0f, 8.7f, 0f, 18.8f, 0.8f, 14.8f, 0.38f, 0.22f, 0.14f)
        // Steel wall pilasters & loading bay roller doors
        for (px in listOf(-7.5f, -2.5f, 2.5f, 7.5f)) {
            mb.addBox(px, 4.2f, 7.1f, 0.45f, 8.4f, 0.32f, 0.16f, 0.17f, 0.19f)
        }
        mb.addBox(-4.8f, 2.2f, 7.06f, 3.8f, 4.2f, 0.12f, 0.14f, 0.15f, 0.18f)
        mb.addBox(4.8f, 2.2f, 7.06f, 3.8f, 4.2f, 0.12f, 0.14f, 0.15f, 0.18f)
        // Dual Smokestacks with warm glowing tops
        mb.addCylinder(6.5f, 10.5f, -4.5f, 1.1f, 12.5f, 10, 0.22f, 0.22f, 0.24f)
        mb.addCylinder(3.2f, 9.6f, -4.5f, 0.85f, 10.5f, 10, 0.24f, 0.23f, 0.24f)
        mb.addCylinder(6.5f, 16.8f, -4.5f, 1.25f, 0.6f, 10, 1.0f, 0.45f, 0.1f, emissive = 1.2f)
        mb.addBox(0f, 5.4f, 7.08f, 17.2f, 0.45f, 0.1f, 1f, 0.72f, 0.05f, 1f, 0.65f)
        return mb.upload()
    }

    fun buildVilla(): GpuMesh {
        val mb = MeshBuilder()
        // Main stucco villa + upper terrace wing + warm windows & terracotta tiled roof
        mb.addBox(0f, 2.4f, 0f, 12.2f, 4.8f, 10.2f, 0.88f, 0.84f, 0.76f)
        mb.addBox(-1.8f, 6.2f, -1.0f, 7.6f, 2.8f, 7.2f, 0.90f, 0.86f, 0.78f)
        mb.addBox(0f, 5.05f, 0f, 13.4f, 0.65f, 11.4f, 0.48f, 0.24f, 0.16f)
        mb.addBox(-1.8f, 7.8f, -1.0f, 8.6f, 0.55f, 8.2f, 0.48f, 0.24f, 0.16f)
        // Porch columns + lit bay windows + garage door
        mb.addBox(-4.8f, 2.4f, 5.5f, 0.35f, 4.8f, 0.35f, 0.92f, 0.90f, 0.86f)
        mb.addBox(0.8f, 2.4f, 5.5f, 0.35f, 4.8f, 0.35f, 0.92f, 0.90f, 0.86f)
        mb.addBox(-2.0f, 2.6f, 5.15f, 4.4f, 2.1f, 0.12f, 0.98f, 0.84f, 0.48f, 1f, 0.95f)
        mb.addBox(3.8f, 1.55f, 5.15f, 3.2f, 2.9f, 0.12f, 0.28f, 0.30f, 0.34f)
        return mb.upload()
    }

    fun buildHoodBuilding(accentR: Float, accentG: Float, accentB: Float): GpuMesh {
        val mb = MeshBuilder()
        // 3-story brick apartment + corner shopfront awning & lit neighborhood windows
        mb.addBox(0f, 5.2f, 0f, 11.8f, 10.4f, 10.6f, 0.46f, 0.28f, 0.22f)
        mb.addBox(0f, 10.6f, 0f, 12.4f, 0.6f, 11.2f, 0.18f, 0.19f, 0.22f)
        // Ground floor stone storefront base + striped neon awning
        mb.addBox(0f, 1.8f, 0f, 12.0f, 3.6f, 10.8f, 0.20f, 0.22f, 0.26f)
        mb.addBox(0f, 3.5f, 5.95f, 10.4f, 0.42f, 1.25f, accentR, accentG, accentB, 1f, 0.35f)
        mb.addBox(0f, 4.0f, 5.45f, 6.2f, 0.55f, 0.14f, accentR, accentG, accentB, 1f, 1.35f)
        mb.addBox(0f, 1.75f, 5.45f, 8.8f, 2.4f, 0.10f, 0.96f, 0.86f, 0.54f, 1f, 0.95f)
        // Upper story apartment windows
        for (wy in listOf(5.8f, 8.4f)) {
            for (wx in listOf(-3.6f, 0f, 3.6f)) {
                mb.addBox(wx, wy, 5.34f, 1.6f, 1.5f, 0.08f, 0.98f, 0.85f, 0.52f, 1f, 0.72f)
                mb.addBox(wx, wy, -5.34f, 1.6f, 1.5f, 0.08f, 0.98f, 0.85f, 0.52f, 1f, 0.62f)
            }
        }
        return mb.upload()
    }

    fun buildHarborPier(): GpuMesh {
        val mb = MeshBuilder()
        // Timber pier deck + concrete support pilings + glowing harbor bollards
        mb.addBox(0f, 0.55f, 0f, 7.6f, 0.45f, 32f, 0.36f, 0.25f, 0.16f)
        for (pz in listOf(-12f, -4f, 4f, 12f)) {
            mb.addCylinder(-3.2f, -0.6f, pz, 0.28f, 2.4f, 8, 0.18f, 0.14f, 0.11f)
            mb.addCylinder(3.2f, -0.6f, pz, 0.28f, 2.4f, 8, 0.18f, 0.14f, 0.11f)
            mb.addCylinder(3.3f, 1.0f, pz, 0.18f, 0.55f, 8, 0.05f, 0.90f, 1.0f, emissive = 1.1f)
        }
        return mb.upload()
    }

    fun buildShippingContainer(r: Float, g: Float, b: Float): GpuMesh {
        val mb = MeshBuilder()
        mb.addBox(0f, 1.5f, 0f, 3.0f, 3.0f, 7.5f, r, g, b)
        mb.addBox(0f, 1.5f, 3.78f, 2.6f, 2.5f, 0.08f, r * 0.75f, g * 0.75f, b * 0.75f)
        return mb.upload()
    }

    /**
     * Lush organic shade tree with tapered bark trunk, subtle root flare, and layered canopy clusters.
     */
    fun buildTree(): GpuMesh {
        val mb = MeshBuilder()
        // Root flare + tapered trunk
        mb.addTaperedCylinder(0f, 0.4f, 0f, 0.42f, 0.62f, 0.8f, 8, 0.30f, 0.20f, 0.12f)
        mb.addTaperedCylinder(0f, 2.5f, 0f, 0.26f, 0.40f, 3.8f, 8, 0.35f, 0.23f, 0.14f)
        // Main & secondary organic leaf clusters
        mb.addEllipsoid(0f, 5.2f, 0f, 2.25f, 1.75f, 2.25f, 6, 8, 0.12f, 0.44f, 0.18f)
        mb.addEllipsoid(-1.0f, 4.7f, 0.8f, 1.45f, 1.25f, 1.45f, 5, 7, 0.16f, 0.52f, 0.22f)
        mb.addEllipsoid(1.05f, 4.8f, -0.75f, 1.40f, 1.20f, 1.40f, 5, 7, 0.14f, 0.48f, 0.20f)
        mb.addEllipsoid(0.15f, 6.4f, 0.1f, 1.50f, 1.35f, 1.50f, 5, 8, 0.20f, 0.60f, 0.25f)
        return mb.upload()
    }

    /**
     * Coastal city palm tree with segmented curved trunk and arched green fronds.
     */
    fun buildPalmTree(): GpuMesh {
        val mb = MeshBuilder()
        // Gently curved segmented trunk
        val segments = 6
        var curX = 0f
        var curY = 0.65f
        for (i in 0 until segments) {
            val radiusBot = 0.34f - i * 0.032f
            val radiusTop = 0.30f - i * 0.032f
            mb.addTaperedCylinder(curX, curY, 0f, radiusTop, radiusBot, 1.35f, 7, 0.42f, 0.31f, 0.22f)
            curX += 0.10f * (i * 0.35f)
            curY += 1.25f
        }
        // Crown heart
        mb.addEllipsoid(curX, curY - 0.15f, 0f, 0.42f, 0.36f, 0.42f, 4, 6, 0.22f, 0.46f, 0.18f)

        // 7 radiating palm fronds (arched inner + drooping outer blade)
        val frondCount = 7
        for (i in 0 until frondCount) {
            val ang = (i.toFloat() / frondCount) * 6.28318f
            val dx = cos(ang)
            val dz = sin(ang)
            val r1 = 1.15f
            val r2 = 2.45f
            val r3 = 3.35f
            val yTop = curY + 0.55f
            val yMid = curY + 0.18f
            val yTip = curY - 0.72f
            val perpX = -dz * 0.36f
            val perpZ = dx * 0.36f
            val leafR = if (i % 2 == 0) 0.16f else 0.20f
            val leafG = if (i % 2 == 0) 0.56f else 0.64f
            val leafB = 0.20f

            // Top-facing frond segments
            mb.addQuad(
                curX - perpX * 0.5f, curY, -perpZ * 0.5f,
                curX + perpX * 0.5f, curY, perpZ * 0.5f,
                curX + dx * r1 + perpX, yTop, dz * r1 + perpZ,
                curX + dx * r1 - perpX, yTop, dz * r1 - perpZ,
                0f, 1f, 0f, leafR, leafG, leafB, 1f, 0f
            )
            mb.addQuad(
                curX + dx * r1 - perpX, yTop, dz * r1 - perpZ,
                curX + dx * r1 + perpX, yTop, dz * r1 + perpZ,
                curX + dx * r2 + perpX * 0.75f, yMid, dz * r2 + perpZ * 0.75f,
                curX + dx * r2 - perpX * 0.75f, yMid, dz * r2 - perpZ * 0.75f,
                0f, 0.9f, 0f, leafR * 1.05f, leafG * 1.06f, leafB, 1f, 0f
            )
            mb.addTri(
                curX + dx * r2 - perpX * 0.75f, yMid, dz * r2 - perpZ * 0.75f,
                curX + dx * r2 + perpX * 0.75f, yMid, dz * r2 + perpZ * 0.75f,
                curX + dx * r3, yTip, dz * r3,
                0f, 0.75f, 0f, leafR * 0.92f, leafG * 0.95f, leafB, 1f, 0f
            )
            // Underside frond segments so canopy stays lush when viewed from street level
            mb.addQuad(
                curX + dx * r1 - perpX, yTop - 0.02f, dz * r1 - perpZ,
                curX + dx * r1 + perpX, yTop - 0.02f, dz * r1 + perpZ,
                curX + perpX * 0.5f, curY - 0.02f, perpZ * 0.5f,
                curX - perpX * 0.5f, curY - 0.02f, -perpZ * 0.5f,
                0f, -1f, 0f, leafR * 0.72f, leafG * 0.72f, leafB * 0.72f, 1f, 0f
            )
            mb.addQuad(
                curX + dx * r2 - perpX * 0.75f, yMid - 0.02f, dz * r2 - perpZ * 0.75f,
                curX + dx * r2 + perpX * 0.75f, yMid - 0.02f, dz * r2 + perpZ * 0.75f,
                curX + dx * r1 + perpX, yTop - 0.02f, dz * r1 + perpZ,
                curX + dx * r1 - perpX, yTop - 0.02f, dz * r1 - perpZ,
                0f, -0.9f, 0f, leafR * 0.75f, leafG * 0.75f, leafB * 0.75f, 1f, 0f
            )
            mb.addTri(
                curX + dx * r2 + perpX * 0.75f, yMid - 0.02f, dz * r2 + perpZ * 0.75f,
                curX + dx * r2 - perpX * 0.75f, yMid - 0.02f, dz * r2 - perpZ * 0.75f,
                curX + dx * r3, yTip - 0.02f, dz * r3,
                0f, -0.75f, 0f, leafR * 0.68f, leafG * 0.68f, leafB * 0.68f, 1f, 0f
            )
        }
        return mb.upload()
    }

    fun buildStreetLamp(): GpuMesh {
        val mb = MeshBuilder()
        mb.addCylinder(0f, 3.0f, 0f, 0.12f, 6.0f, 6, 0.18f, 0.20f, 0.25f)
        mb.addBox(0.6f, 5.9f, 0f, 1.4f, 0.14f, 0.18f, 0.20f, 0.22f, 0.28f)
        mb.addBox(1.1f, 5.78f, 0f, 0.55f, 0.12f, 0.30f, 0.98f, 0.94f, 0.78f, 1f, 1.85f)
        return mb.upload()
    }

    fun buildBankBuilding(): GpuMesh {
        val mb = MeshBuilder()
        // Marble plaza steps & grand plinth
        mb.addBox(0f, 0.3f, 0f, 18.6f, 0.6f, 16.4f, 0.72f, 0.72f, 0.74f)
        mb.addBox(0f, 0.75f, 0f, 17.6f, 0.35f, 15.2f, 0.80f, 0.79f, 0.76f)
        // Main neoclassical limestone bank hall
        mb.addBox(0f, 5.4f, -0.6f, 16.0f, 9.0f, 12.6f, 0.86f, 0.84f, 0.79f)
        // Dark steel & gold cornice + stepped vault crown
        mb.addBox(0f, 10.2f, -0.6f, 16.8f, 0.8f, 13.4f, 0.20f, 0.22f, 0.26f)
        mb.addBox(0f, 10.85f, -0.6f, 15.2f, 0.55f, 11.8f, 0.92f, 0.74f, 0.22f, 1f, 0.55f)
        // Front neoclassical portico columns (-Z faces the Downtown plaza at (40,38))
        for (cx in listOf(-6.2f, -2.4f, 2.4f, 6.2f)) {
            mb.addCylinder(cx, 5.2f, -7.2f, 0.48f, 8.6f, 10, 0.92f, 0.90f, 0.85f)
            mb.addBox(cx, 1.1f, -7.2f, 1.15f, 0.5f, 1.15f, 0.78f, 0.76f, 0.72f)
            mb.addBox(cx, 9.5f, -7.2f, 1.15f, 0.45f, 1.15f, 0.88f, 0.72f, 0.24f)
        }
        // Gold-bronze vault marquee & glowing emerald/gold BANK emblem strip on front (-Z)
        mb.addBox(0f, 8.3f, -7.5f, 10.6f, 1.05f, 0.32f, 0.12f, 0.14f, 0.18f)
        mb.addBox(0f, 8.3f, -7.68f, 9.6f, 0.55f, 0.10f, 0.15f, 0.95f, 0.55f, 1f, 1.65f)
        // Illuminated atrium vault doors & gold architrave
        mb.addBox(0f, 2.8f, -6.95f, 4.2f, 4.2f, 0.22f, 0.88f, 0.70f, 0.18f)
        mb.addBox(0f, 2.5f, -7.08f, 3.2f, 3.6f, 0.10f, 0.95f, 0.88f, 0.58f, 1f, 1.25f)
        // Tall arched golden windows along sides
        for (wx in listOf(-5.2f, 5.2f)) {
            mb.addBox(wx, 4.6f, -6.95f, 1.8f, 4.8f, 0.12f, 0.95f, 0.85f, 0.50f, 1f, 0.85f)
        }
        for (wz in listOf(-3.4f, 0f, 3.4f)) {
            mb.addBox(-8.06f, 5.2f, wz, 0.12f, 4.6f, 1.9f, 0.94f, 0.84f, 0.50f, 1f, 0.75f)
            mb.addBox(8.06f, 5.2f, wz, 0.12f, 4.6f, 1.9f, 0.94f, 0.84f, 0.50f, 1f, 0.75f)
        }
        return mb.upload()
    }

    fun buildWeaponShopBuilding(): GpuMesh {
        val mb = MeshBuilder()
        // Reinforced gunmetal tactical armory bunker
        mb.addBox(0f, 2.8f, 0f, 11.4f, 5.6f, 9.2f, 0.15f, 0.16f, 0.19f)
        mb.addBox(0f, 5.85f, 0f, 12.0f, 0.55f, 9.8f, 0.10f, 0.11f, 0.14f)
        // Armored corner pilasters & steel front canopy
        mb.addBox(-5.4f, 2.8f, 4.7f, 0.8f, 5.6f, 0.4f, 0.24f, 0.25f, 0.28f)
        mb.addBox(5.4f, 2.8f, 4.7f, 0.8f, 5.6f, 0.4f, 0.24f, 0.25f, 0.28f)
        mb.addBox(0f, 3.8f, 5.2f, 10.2f, 0.35f, 1.4f, 0.18f, 0.19f, 0.22f)
        // Bright crimson & amber neon ARMORY signboards on front & back
        mb.addBox(0f, 4.85f, 4.72f, 8.6f, 0.95f, 0.24f, 0.96f, 0.14f, 0.26f, 1f, 1.55f)
        mb.addBox(0f, 4.85f, -4.72f, 8.6f, 0.95f, 0.24f, 0.96f, 0.14f, 0.26f, 1f, 1.35f)
        mb.addBox(0f, 4.85f, 4.86f, 5.8f, 0.32f, 0.08f, 1.0f, 0.76f, 0.10f, 1f, 1.75f)
        // Illuminated weapon showcase window & tactical double doors
        mb.addBox(-2.6f, 1.95f, 4.66f, 3.8f, 2.2f, 0.10f, 1.0f, 0.72f, 0.24f, 1f, 1.1f)
        mb.addBox(2.8f, 1.65f, 4.66f, 2.4f, 3.1f, 0.12f, 0.95f, 0.22f, 0.30f, 1f, 0.95f)
        return mb.upload()
    }

    fun buildCarShopBuilding(): GpuMesh {
        val mb = MeshBuilder()
        // Sleek glass & carbon auto dealership showroom
        mb.addBox(0f, 0.22f, 0f, 13.8f, 0.44f, 10.6f, 0.18f, 0.20f, 0.24f)
        // Back service bay core + cantilevered showroom roof
        mb.addBox(0f, 3.1f, -2.6f, 12.6f, 5.4f, 4.8f, 0.14f, 0.17f, 0.22f)
        mb.addBox(0f, 5.95f, 0.2f, 13.8f, 0.52f, 10.4f, 0.20f, 0.23f, 0.29f)
        // Neon cyan flagship showroom halo & amber speed arch
        mb.addBox(0f, 6.25f, 5.35f, 13.4f, 0.36f, 0.25f, 0.0f, 0.92f, 1.0f, 1f, 1.65f)
        mb.addBox(0f, 6.25f, -4.95f, 13.4f, 0.36f, 0.25f, 0.0f, 0.92f, 1.0f, 1f, 1.45f)
        mb.addBox(0f, 5.2f, 5.35f, 7.6f, 0.75f, 0.24f, 1.0f, 0.68f, 0.08f, 1f, 1.55f)
        // Panoramic illuminated showroom glass walls & steel columns
        for (px in listOf(-6.2f, -2.1f, 2.1f, 6.2f)) {
            mb.addBox(px, 3.1f, 4.9f, 0.45f, 5.4f, 0.45f, 0.74f, 0.78f, 0.84f)
        }
        mb.addBox(-4.1f, 2.5f, 4.75f, 3.6f, 3.8f, 0.10f, 0.22f, 0.78f, 0.95f, 1f, 0.85f)
        mb.addBox(4.1f, 2.5f, 4.75f, 3.6f, 3.8f, 0.10f, 0.22f, 0.78f, 0.95f, 1f, 0.85f)
        mb.addBox(0f, 2.1f, 4.75f, 3.6f, 3.4f, 0.10f, 0.10f, 0.92f, 1.0f, 1f, 1.05f)
        return mb.upload()
    }

    fun buildWeaponProp(style: Int = 0): GpuMesh {
        val mb = MeshBuilder()
        when (style) {
            1 -> { // Viper SMG: compact tactical receiver, perforated shroud, long vertical magazine & holographic sight
                mb.addBox(0f, 0.03f, 0.16f, 0.065f, 0.095f, 0.42f, 0.16f, 0.18f, 0.22f) // Receiver
                mb.addCylinder(0f, 0.04f, 0.44f, 0.022f, 0.18f, 8, 0.28f, 0.30f, 0.35f, axisZ = true) // Suppressor barrel
                mb.addBox(0f, -0.07f, 0.02f, 0.052f, 0.14f, 0.075f, 0.10f, 0.11f, 0.13f) // Grip
                mb.addBox(0f, -0.10f, 0.20f, 0.045f, 0.20f, 0.060f, 0.22f, 0.24f, 0.28f) // Extended mag
                mb.addBox(0f, -0.05f, 0.32f, 0.042f, 0.09f, 0.045f, 0.12f, 0.13f, 0.16f) // Vertical foregrip
                mb.addBox(0f, 0.095f, 0.14f, 0.042f, 0.04f, 0.08f, 0.0f, 0.92f, 1.0f, 1f, 1.4f) // Neon holo sight
            }
            2 -> { // Breacher 12G Shotgun: heavy twin-tube barrel, ribbed pump, dark walnut/polymer stock
                mb.addBox(0f, 0.02f, -0.08f, 0.060f, 0.11f, 0.28f, 0.28f, 0.16f, 0.10f) // Stock
                mb.addBox(0f, 0.03f, 0.16f, 0.070f, 0.10f, 0.30f, 0.18f, 0.20f, 0.24f) // Receiver
                mb.addBox(0f, -0.06f, 0.03f, 0.055f, 0.12f, 0.075f, 0.12f, 0.12f, 0.14f) // Pistol grip
                mb.addCylinder(0f, 0.055f, 0.48f, 0.024f, 0.44f, 8, 0.24f, 0.26f, 0.30f, axisZ = true) // Long barrel
                mb.addCylinder(0f, 0.015f, 0.44f, 0.020f, 0.36f, 8, 0.20f, 0.22f, 0.25f, axisZ = true) // Tube mag
                mb.addBox(0f, 0.005f, 0.36f, 0.068f, 0.065f, 0.18f, 0.36f, 0.20f, 0.12f) // Ribbed pump
            }
            3 -> { // Apex Plasma Carbine: sleek long rifle frame, crimson/cyan glowing energy core & precision scope
                mb.addBox(0f, 0.02f, -0.08f, 0.062f, 0.11f, 0.24f, 0.12f, 0.13f, 0.16f) // Tactical buttstock
                mb.addBox(0f, 0.035f, 0.22f, 0.072f, 0.11f, 0.52f, 0.18f, 0.20f, 0.25f) // Carbine body
                mb.addBox(0f, 0.045f, 0.32f, 0.080f, 0.032f, 0.30f, 1.0f, 0.16f, 0.34f, 1f, 1.65f) // Plasma rail glow
                mb.addBox(0f, -0.07f, 0.03f, 0.052f, 0.13f, 0.072f, 0.10f, 0.11f, 0.13f) // Grip
                mb.addBox(0f, -0.09f, 0.22f, 0.046f, 0.15f, 0.075f, 0.15f, 0.16f, 0.20f) // Angled mag
                mb.addCylinder(0f, 0.04f, 0.54f, 0.020f, 0.22f, 8, 0.32f, 0.35f, 0.40f, axisZ = true) // Barrel
                mb.addCylinder(0f, 0.115f, 0.18f, 0.024f, 0.18f, 8, 0.12f, 0.14f, 0.18f, axisZ = true) // Optic scope
            }
            else -> { // Kestrel 9mm Pistol: crisp two-tone slide, frame, grip, trigger guard & iron sights
                mb.addBox(0f, 0.035f, 0.12f, 0.052f, 0.055f, 0.30f, 0.30f, 0.34f, 0.40f) // Brushed steel slide
                mb.addBox(0f, 0.002f, 0.11f, 0.048f, 0.035f, 0.27f, 0.12f, 0.13f, 0.15f) // Lower frame rail
                mb.addBox(0f, -0.068f, 0.01f, 0.046f, 0.13f, 0.072f, 0.10f, 0.10f, 0.12f) // Angled grip
                mb.addBox(0f, -0.032f, 0.085f, 0.018f, 0.042f, 0.065f, 0.14f, 0.15f, 0.17f) // Trigger guard
                mb.addCylinder(0f, 0.038f, 0.28f, 0.014f, 0.06f, 8, 0.18f, 0.20f, 0.22f, axisZ = true) // Muzzle
                mb.addBox(0f, 0.070f, 0.24f, 0.016f, 0.018f, 0.022f, 1.0f, 0.78f, 0.15f, 1f, 1.3f) // Glowing front sight
            }
        }
        return mb.upload()
    }

    fun buildStuntRamp(): GpuMesh {
        val mb = MeshBuilder()
        mb.addWedgeRamp(0f, 0f, 0f, 6.5f, 2.8f, 9.5f, 0.22f, 0.26f, 0.34f, 1f, 0.65f, 0.05f)
        return mb.upload()
    }

    fun buildExplosiveBarrel(): GpuMesh {
        val mb = MeshBuilder()
        mb.addCylinder(0f, 0.65f, 0f, 0.42f, 1.3f, 12, 0.88f, 0.12f, 0.15f)
        mb.addCylinder(0f, 0.65f, 0f, 0.44f, 0.25f, 12, 1.0f, 0.78f, 0.08f, emissive = 0.75f)
        return mb.upload()
    }

    fun buildLootCrate(): GpuMesh {
        val mb = MeshBuilder()
        mb.addBox(0f, 0.55f, 0f, 1.1f, 1.1f, 1.1f, 0.15f, 0.20f, 0.28f)
        mb.addBox(0f, 0.55f, 0f, 1.16f, 0.22f, 1.16f, 0.0f, 0.90f, 1.0f, 1f, 1.3f)
        return mb.upload()
    }

    private fun addSlopedCabinGlassAndPillars(
        paintMb: MeshBuilder,
        trimMb: MeshBuilder,
        baseY: Float,
        height: Float,
        width: Float,
        frontZ: Float,
        rearZ: Float
    ) {
        val hw = width * 0.5f
        val topHw = hw * 0.78f
        val topFrontZ = frontZ - 0.54f
        val topRearZ = rearZ + 0.46f
        val topY = baseY + height

        // Painted roof skin & subtle roof arch
        paintMb.addBox(0f, topY + 0.025f, (topFrontZ + topRearZ) * 0.5f, topHw * 1.94f, 0.06f, (topFrontZ - topRearZ), 1f, 1f, 1f)
        // Painted A-pillars & C-pillars framing glass
        val midFrontZ = (frontZ + topFrontZ) * 0.5f
        val midRearZ = (rearZ + topRearZ) * 0.5f
        val midY = (baseY + topY) * 0.5f
        val midHw = (hw + topHw) * 0.5f
        paintMb.addTaperedBox(-midHw + 0.04f, midY, midFrontZ, 0.08f, 0.09f, height, 0.14f, 0.14f, 1f, 1f, 1f)
        paintMb.addTaperedBox(midHw - 0.04f, midY, midFrontZ, 0.08f, 0.09f, height, 0.14f, 0.14f, 1f, 1f, 1f)
        paintMb.addTaperedBox(-midHw + 0.04f, midY, midRearZ, 0.11f, 0.14f, height, 0.24f, 0.28f, 1f, 1f, 1f)
        paintMb.addTaperedBox(midHw - 0.04f, midY, midRearZ, 0.11f, 0.14f, height, 0.24f, 0.28f, 1f, 1f, 1f)

        // Dark tinted glossy windshield, rear glass, side glass & B-pillars
        trimMb.addQuad(-hw + 0.07f, baseY, frontZ, hw - 0.07f, baseY, frontZ, topHw - 0.05f, topY, topFrontZ, -topHw + 0.05f, topY, topFrontZ, 0f, 0.55f, 0.83f, 0.06f, 0.10f, 0.16f, 1f, 0.28f)
        trimMb.addQuad(hw - 0.07f, baseY, rearZ, -hw + 0.07f, baseY, rearZ, -topHw + 0.05f, topY, topRearZ, topHw - 0.05f, topY, topRearZ, 0f, 0.55f, -0.83f, 0.05f, 0.08f, 0.13f, 1f, 0.22f)
        trimMb.addQuad(hw, baseY, frontZ - 0.08f, hw, baseY, rearZ + 0.08f, topHw, topY, topRearZ, topHw, topY, topFrontZ, 0.9f, 0.35f, 0f, 0.06f, 0.09f, 0.14f, 1f, 0.22f)
        trimMb.addQuad(-hw, baseY, rearZ + 0.08f, -hw, baseY, frontZ - 0.08f, -topHw, topY, topFrontZ, -topHw, topY, topRearZ, -0.9f, 0.35f, 0f, 0.06f, 0.09f, 0.14f, 1f, 0.22f)
        // Center B-pillar window dividers
        trimMb.addBox(-midHw - 0.01f, midY, (frontZ + rearZ) * 0.5f, 0.04f, height * 0.92f, 0.10f, 0.05f, 0.05f, 0.07f)
        trimMb.addBox(midHw + 0.01f, midY, (frontZ + rearZ) * 0.5f, 0.04f, height * 0.92f, 0.10f, 0.05f, 0.05f, 0.07f)
    }

    /**
     * Returns (paintShellMesh, trimGlassLightsMesh) so metallic car paint never muddies
     * glass windows, carbon splitters, chrome exhausts, or glowing LED headlights/taillights.
     */
    fun buildCarMeshes(styleIndex: Int): Pair<GpuMesh, GpuMesh> {
        val paintMb = MeshBuilder()
        val trimMb = MeshBuilder()

        // Common sculpted wheel-arch flares & undercarriage floorpan (tailored per vehicle class)
        trimMb.addBox(0f, 0.26f, 0f, 1.78f, 0.08f, 4.18f, 0.05f, 0.05f, 0.06f)
        val archZ = when (styleIndex) {
            4 -> 1.50f
            5, 6 -> 1.42f
            else -> 1.38f
        }
        val archX = if (styleIndex >= 4) 1.02f else 0.96f
        val archY = when (styleIndex) {
            4 -> 0.86f
            5, 6 -> 0.80f
            else -> 0.72f
        }
        val archPositions = listOf(
            Pair(-archX, archZ), Pair(archX, archZ),
            Pair(-archX, -archZ), Pair(archX, -archZ)
        )
        for ((ax, az) in archPositions) {
            paintMb.addBox(ax, archY, az, 0.24f, 0.18f, 1.02f, 0.96f, 0.96f, 0.96f)
            trimMb.addBox(ax * 0.98f, archY - 0.08f, az, 0.26f, 0.08f, 0.98f, 0.07f, 0.07f, 0.09f)
        }

        when (styleIndex) {
            1 -> { // Apex VX Hyper Supercar: aerodynamic wedge nose, side scoops, rear louvers
                paintMb.addTaperedBox(0f, 0.44f, 0.10f, 1.98f, 2.08f, 0.34f, 4.30f, 4.48f, 1f, 1f, 1f)
                paintMb.addTaperedBox(0f, 0.60f, 1.48f, 1.72f, 1.92f, 0.18f, 1.48f, 1.72f, 0.96f, 0.96f, 0.96f)
                paintMb.addBox(-1.04f, 0.52f, -0.20f, 0.14f, 0.32f, 1.35f, 0.92f, 0.92f, 0.92f)
                paintMb.addBox(1.04f, 0.52f, -0.20f, 0.14f, 0.32f, 1.35f, 0.92f, 0.92f, 0.92f)
                trimMb.addBox(-0.98f, 0.52f, 0.35f, 0.12f, 0.26f, 0.28f, 0.06f, 0.06f, 0.08f)
                trimMb.addBox(0.98f, 0.52f, 0.35f, 0.12f, 0.26f, 0.28f, 0.06f, 0.06f, 0.08f)
                addSlopedCabinGlassAndPillars(paintMb, trimMb, 0.66f, 0.42f, 1.64f, 0.86f, -1.18f)
                for (l in 0..3) {
                    trimMb.addBox(0f, 0.66f - l * 0.03f, -1.38f - l * 0.22f, 1.15f, 0.04f, 0.12f, 0.10f, 0.10f, 0.12f)
                }
                trimMb.addBox(0f, 0.26f, 2.28f, 2.08f, 0.08f, 0.26f, 0.08f, 0.09f, 0.11f)
                trimMb.addBox(0f, 0.28f, -2.26f, 1.92f, 0.16f, 0.22f, 0.07f, 0.08f, 0.10f)
            }
            2 -> { // Ironclad V8 Muscle: bold hood bulge, chrome supercharger, muscular rear haunches
                paintMb.addBox(0f, 0.54f, 0f, 2.00f, 0.46f, 4.52f, 1f, 1f, 1f)
                paintMb.addTaperedBox(0f, 0.82f, 1.25f, 1.60f, 1.88f, 0.16f, 1.48f, 1.65f, 0.98f, 0.98f, 0.98f)
                trimMb.addBox(0f, 0.96f, 1.22f, 0.52f, 0.18f, 0.72f, 0.78f, 0.80f, 0.85f)
                trimMb.addBox(0f, 1.07f, 1.38f, 0.44f, 0.10f, 0.22f, 0.12f, 0.12f, 0.14f)
                trimMb.addCylinder(-0.12f, 1.07f, 1.50f, 0.055f, 0.06f, 8, 0.88f, 0.12f, 0.16f)
                trimMb.addCylinder(0.12f, 1.07f, 1.50f, 0.055f, 0.06f, 8, 0.88f, 0.12f, 0.16f)
                addSlopedCabinGlassAndPillars(paintMb, trimMb, 0.80f, 0.44f, 1.64f, 0.64f, -1.26f)
                trimMb.addBox(0f, 0.30f, 2.28f, 2.02f, 0.12f, 0.18f, 0.08f, 0.08f, 0.10f)
            }
            3 -> { // Nomad Baja Raid Offroader: lifted pickup cab, bull-bar, roll-bar, roof LEDs, spare tire
                paintMb.addBox(0f, 0.74f, 0.20f, 2.08f, 0.52f, 4.10f, 1f, 1f, 1f)
                paintMb.addTaperedBox(0f, 1.02f, 1.42f, 1.72f, 1.98f, 0.14f, 1.24f, 1.40f, 0.96f, 0.96f, 0.96f)
                addSlopedCabinGlassAndPillars(paintMb, trimMb, 1.04f, 0.48f, 1.76f, 0.86f, -0.35f)
                trimMb.addBox(0f, 0.92f, -1.18f, 1.56f, 0.24f, 1.35f, 0.08f, 0.08f, 0.10f)
                trimMb.addCylinder(-0.74f, 1.28f, -0.52f, 0.05f, 0.56f, 8, 0.14f, 0.15f, 0.18f)
                trimMb.addCylinder(0.74f, 1.28f, -0.52f, 0.05f, 0.56f, 8, 0.14f, 0.15f, 0.18f)
                trimMb.addBox(0f, 1.54f, -0.52f, 1.54f, 0.08f, 0.09f, 0.14f, 0.15f, 0.18f)
                trimMb.addBox(0f, 1.58f, 0.32f, 1.46f, 0.12f, 0.18f, 1.0f, 0.90f, 0.55f, 1f, 1.3f)
                trimMb.addBox(0f, 0.62f, 2.32f, 1.65f, 0.28f, 0.14f, 0.14f, 0.15f, 0.18f)
                trimMb.addCylinder(0f, 0.88f, -2.02f, 0.38f, 0.24f, 12, 0.07f, 0.07f, 0.08f)
            }
            4 -> { // Titan Heavy Box Truck: tall cab-over / commercial nose + full ribbed cargo box & step tanks
                paintMb.addBox(0f, 0.95f, 1.58f, 2.02f, 0.96f, 1.38f, 1f, 1f, 1f) // Cab body
                paintMb.addBox(0f, 1.50f, 2.24f, 1.88f, 0.42f, 0.10f, 0.14f, 0.16f, 0.20f) // Tall cab brow & glass visor
                trimMb.addBox(0f, 1.55f, 2.27f, 1.66f, 0.48f, 0.06f, 0.06f, 0.10f, 0.16f, 1f, 0.25f) // Flat windshield
                paintMb.addBox(0f, 1.92f, 1.48f, 1.98f, 0.14f, 1.24f, 0.95f, 0.95f, 0.95f) // Cab roof
                // Large ribbed commercial cargo box
                paintMb.addBox(0f, 1.62f, -0.68f, 2.20f, 1.68f, 3.16f, 0.96f, 0.96f, 0.98f)
                // Steel cargo box trim rails & rear roll-up door
                trimMb.addBox(0f, 2.48f, -0.68f, 2.24f, 0.08f, 3.20f, 0.24f, 0.26f, 0.30f)
                trimMb.addBox(0f, 1.58f, -2.27f, 1.94f, 1.42f, 0.08f, 0.62f, 0.65f, 0.70f)
                // Amber roof clearance markers
                for (mx in listOf(-0.65f, 0f, 0.65f)) {
                    trimMb.addBox(mx, 2.50f, 0.88f, 0.14f, 0.08f, 0.08f, 1.0f, 0.65f, 0.08f, 1f, 1.4f)
                }
                // Diesel saddle tanks & heavy chrome front bumper
                trimMb.addCylinder(-0.98f, 0.56f, 0.28f, 0.22f, 0.95f, 10, 0.52f, 0.55f, 0.60f, axisZ = true)
                trimMb.addCylinder(0.98f, 0.56f, 0.28f, 0.22f, 0.95f, 10, 0.52f, 0.55f, 0.60f, axisZ = true)
                trimMb.addBox(0f, 0.42f, 2.30f, 2.12f, 0.26f, 0.18f, 0.72f, 0.75f, 0.80f)
            }
            5 -> { // Atlas V8 Crew Pickup: full 4-door crew cab, side step bars, deep sculpted open bed
                paintMb.addBox(0f, 0.68f, 0.14f, 2.08f, 0.52f, 4.44f, 1f, 1f, 1f)
                paintMb.addTaperedBox(0f, 0.98f, 1.48f, 1.78f, 2.02f, 0.14f, 1.28f, 1.46f, 0.97f, 0.97f, 0.97f)
                addSlopedCabinGlassAndPillars(paintMb, trimMb, 0.98f, 0.52f, 1.78f, 0.84f, -0.58f)
                // Pickup bed walls & dark bedliner floor + tailgate handle
                paintMb.addBox(-0.92f, 1.02f, -1.40f, 0.20f, 0.34f, 1.62f, 0.98f, 0.98f, 0.98f)
                paintMb.addBox(0.92f, 1.02f, -1.40f, 0.20f, 0.34f, 1.62f, 0.98f, 0.98f, 0.98f)
                paintMb.addBox(0f, 1.00f, -2.14f, 1.98f, 0.34f, 0.16f, 0.96f, 0.96f, 0.96f)
                trimMb.addBox(0f, 0.88f, -1.36f, 1.64f, 0.12f, 1.46f, 0.07f, 0.08f, 0.09f)
                // Side running boards & front brush bumper
                trimMb.addBox(-1.08f, 0.38f, 0.15f, 0.16f, 0.07f, 1.95f, 0.12f, 0.13f, 0.15f)
                trimMb.addBox(1.08f, 0.38f, 0.15f, 0.16f, 0.07f, 1.95f, 0.12f, 0.13f, 0.15f)
                trimMb.addBox(0f, 0.52f, 2.30f, 1.88f, 0.24f, 0.18f, 0.14f, 0.15f, 0.18f)
            }
            6 -> { // Sentinel Armored SUV: tall commanding 5-door executive silhouette, roof rack rails, rear wing
                paintMb.addBox(0f, 0.66f, 0f, 2.06f, 0.54f, 4.50f, 1f, 1f, 1f)
                paintMb.addTaperedBox(0f, 0.96f, 1.46f, 1.76f, 2.00f, 0.14f, 1.24f, 1.44f, 0.97f, 0.97f, 0.97f)
                addSlopedCabinGlassAndPillars(paintMb, trimMb, 0.96f, 0.56f, 1.78f, 0.82f, -1.78f)
                // Brushed aluminum roof rack rails & crossbars
                trimMb.addBox(-0.64f, 1.57f, -0.58f, 0.06f, 0.07f, 2.10f, 0.72f, 0.75f, 0.80f)
                trimMb.addBox(0.64f, 1.57f, -0.58f, 0.06f, 0.07f, 2.10f, 0.72f, 0.75f, 0.80f)
                trimMb.addBox(0f, 1.58f, -0.05f, 1.28f, 0.05f, 0.08f, 0.18f, 0.19f, 0.22f)
                trimMb.addBox(0f, 1.58f, -1.15f, 1.28f, 0.05f, 0.08f, 0.18f, 0.19f, 0.22f)
                // Tactical bullbar + heavy rear bash bumper
                trimMb.addBox(0f, 0.56f, 2.30f, 1.72f, 0.30f, 0.16f, 0.12f, 0.13f, 0.15f)
                trimMb.addBox(0f, 0.40f, -2.26f, 1.98f, 0.20f, 0.16f, 0.12f, 0.13f, 0.15f)
            }
            else -> { // Interceptor GT Coupe: sculpted hood creases, side skirts, fastback trunk
                paintMb.addTaperedBox(0f, 0.49f, 0f, 1.88f, 1.98f, 0.42f, 4.26f, 4.44f, 1f, 1f, 1f)
                paintMb.addTaperedBox(0f, 0.71f, 1.42f, 1.58f, 1.82f, 0.14f, 1.36f, 1.52f, 0.97f, 0.97f, 0.97f)
                addSlopedCabinGlassAndPillars(paintMb, trimMb, 0.72f, 0.45f, 1.62f, 0.78f, -1.20f)
                trimMb.addBox(-0.99f, 0.34f, 0f, 0.08f, 0.10f, 2.25f, 0.08f, 0.09f, 0.11f)
                trimMb.addBox(0.99f, 0.34f, 0f, 0.08f, 0.10f, 2.25f, 0.08f, 0.09f, 0.11f)
                trimMb.addBox(0f, 0.28f, 2.24f, 1.94f, 0.09f, 0.18f, 0.08f, 0.09f, 0.11f)
                trimMb.addBox(0f, 0.30f, -2.22f, 1.76f, 0.14f, 0.16f, 0.07f, 0.08f, 0.10f)
            }
        }

        // Detailed Side Mirrors
        val mirrorY = if (styleIndex >= 4) 1.08f else 0.80f
        val mirrorX = if (styleIndex >= 4) 1.12f else 1.02f
        paintMb.addBox(-mirrorX, mirrorY, 0.72f, 0.22f, 0.10f, 0.14f, 1f, 1f, 1f)
        paintMb.addBox(mirrorX, mirrorY, 0.72f, 0.22f, 0.10f, 0.14f, 1f, 1f, 1f)

        // Chrome Quad Exhaust Tips (-Z)
        for (ex in listOf(-0.62f, -0.44f, 0.44f, 0.62f)) {
            trimMb.addCylinder(ex, 0.32f, -2.24f, 0.065f, 0.18f, 8, 0.80f, 0.84f, 0.90f)
        }
        // Front Dark Mesh Grille & Lower Air Dam
        val lightY = if (styleIndex >= 4) 0.72f else 0.54f
        trimMb.addBox(0f, lightY - 0.10f, 2.22f, 1.02f, 0.26f, 0.08f, 0.05f, 0.05f, 0.07f)
        // Bright Crisp LED Headlights (+Z) + Amber Side Markers
        trimMb.addBox(-0.70f, lightY, 2.24f, 0.44f, 0.13f, 0.08f, 1.0f, 0.97f, 0.86f, 1f, 1.8f)
        trimMb.addBox(0.70f, lightY, 2.24f, 0.44f, 0.13f, 0.08f, 1.0f, 0.97f, 0.86f, 1f, 1.8f)
        trimMb.addBox(-0.95f, lightY - 0.02f, 2.16f, 0.08f, 0.10f, 0.14f, 1.0f, 0.58f, 0.08f, 1f, 1.2f)
        trimMb.addBox(0.95f, lightY - 0.02f, 2.16f, 0.08f, 0.10f, 0.14f, 1.0f, 0.58f, 0.08f, 1f, 1.2f)
        // Ruby Crimson LED Taillights (-Z)
        val tailY = if (styleIndex >= 4) 0.82f else 0.58f
        trimMb.addBox(-0.70f, tailY, -2.23f, 0.50f, 0.14f, 0.08f, 1.0f, 0.08f, 0.16f, 1f, 1.6f)
        trimMb.addBox(0.70f, tailY, -2.23f, 0.50f, 0.14f, 0.08f, 1.0f, 0.08f, 0.16f, 1f, 1.6f)
        trimMb.addBox(0f, tailY + 0.04f, -2.22f, 0.72f, 0.05f, 0.06f, 0.95f, 0.08f, 0.16f, 1f, 1.1f)

        return Pair(paintMb.upload(), trimMb.upload())
    }

    fun buildWheel(): GpuMesh {
        val mb = MeshBuilder()
        // Outer rubber tire & beveled shoulders
        mb.addCylinder(0f, 0f, 0f, 0.39f, 0.28f, 16, 0.065f, 0.068f, 0.075f, axisX = true)
        mb.addCylinder(0f, 0f, 0f, 0.35f, 0.30f, 16, 0.09f, 0.09f, 0.10f, axisX = true)
        // Deep-dish dark inner brake rotor + crimson performance caliper
        mb.addCylinder(0f, 0f, 0f, 0.25f, 0.22f, 12, 0.28f, 0.30f, 0.34f, axisX = true)
        mb.addBox(0f, 0.12f, 0.12f, 0.24f, 0.14f, 0.10f, 0.92f, 0.12f, 0.18f)
        // 5-Spoke Metallic Alloy Rim & Center Hub
        mb.addCylinder(0f, 0f, 0f, 0.08f, 0.32f, 10, 0.85f, 0.88f, 0.94f, axisX = true)
        for (i in 0 until 5) {
            val a = (i * 72f) * (Math.PI / 180.0).toFloat()
            val cy = cos(a) * 0.13f
            val cz = sin(a) * 0.13f
            mb.addBox(0f, cy, cz, 0.31f, 0.055f, 0.055f, 0.82f, 0.85f, 0.92f)
        }
        return mb.upload()
    }

    fun buildSpoiler(): GpuMesh {
        val mb = MeshBuilder()
        // Twin carbon uprights + wide airfoil blade + angled endplates
        mb.addBox(-0.56f, 0.18f, 0f, 0.06f, 0.34f, 0.24f, 0.10f, 0.11f, 0.14f)
        mb.addBox(0.56f, 0.18f, 0f, 0.06f, 0.34f, 0.24f, 0.10f, 0.11f, 0.14f)
        mb.addBox(0f, 0.36f, -0.02f, 1.84f, 0.07f, 0.40f, 0.14f, 0.15f, 0.18f)
        mb.addBox(-0.93f, 0.36f, -0.02f, 0.04f, 0.22f, 0.44f, 0.88f, 0.14f, 0.24f)
        mb.addBox(0.93f, 0.36f, -0.02f, 0.04f, 0.22f, 0.44f, 0.88f, 0.14f, 0.24f)
        return mb.upload()
    }

    /**
     * Anatomically proportioned realistic human head (neck, sculpted cranium & jaw, ears,
     * 3D nose bridge, natural eye whites + dark irises, eyebrows, lips, sculpted hair & beard).
     * hairStyle: 0 = short masculine textured fade, 1 = rugged short crop + jawline beard,
     * 2 = sleek side-parted, 3 = female shoulder-length/ponytail, 4 = street cap/hoodie.
     */
    fun buildRealisticHead(
        skinR: Float, skinG: Float, skinB: Float,
        hairR: Float, hairG: Float, hairB: Float,
        isMale: Boolean = true,
        hasBeard: Boolean = false,
        hairStyle: Int = 0,
        hasHoodUp: Boolean = false,
        hoodR: Float = 0.14f,
        hoodG: Float = 0.15f,
        hoodB: Float = 0.18f
    ): GpuMesh {
        val mb = MeshBuilder()
        // Neck cylinder connecting cleanly into torso collar
        mb.addTaperedCylinder(0f, 0.05f, -0.01f, 0.072f, 0.085f, 0.14f, 8, skinR * 0.92f, skinG * 0.90f, skinB * 0.88f)

        // Cranium (ellipsoid) & masculine/feminine jawline taper
        val headWidth = if (isMale) 0.135f else 0.122f
        mb.addEllipsoid(0f, 0.245f, 0f, headWidth, 0.145f, 0.142f, 8, 12, skinR, skinG, skinB)
        mb.addTaperedBox(
            cx = 0f, cy = 0.155f, cz = 0.025f,
            topW = if (isMale) 0.23f else 0.20f,
            botW = if (isMale) 0.15f else 0.115f,
            height = 0.11f,
            topD = 0.22f, botD = 0.16f,
            r = skinR * 0.96f, g = skinG * 0.96f, b = skinB * 0.96f
        )

        // Ears
        mb.addBox(-headWidth - 0.012f, 0.225f, -0.01f, 0.028f, 0.068f, 0.036f, skinR * 0.90f, skinG * 0.88f, skinB * 0.88f)
        mb.addBox(headWidth + 0.012f, 0.225f, -0.01f, 0.028f, 0.068f, 0.036f, skinR * 0.90f, skinG * 0.88f, skinB * 0.88f)

        // 3D Nose bridge & tip
        mb.addTaperedBox(0f, 0.215f, 0.138f, 0.026f, 0.042f, 0.068f, 0.034f, 0.048f, skinR * 0.95f, skinG * 0.92f, skinB * 0.90f)

        // Natural eyes (sclera + dark iris) and brows
        mb.addBox(-0.046f, 0.248f, 0.126f, 0.040f, 0.020f, 0.016f, 0.95f, 0.95f, 0.95f)
        mb.addBox(0.046f, 0.248f, 0.126f, 0.040f, 0.020f, 0.016f, 0.95f, 0.95f, 0.95f)
        mb.addBox(-0.046f, 0.248f, 0.134f, 0.018f, 0.018f, 0.008f, 0.10f, 0.10f, 0.12f)
        mb.addBox(0.046f, 0.248f, 0.134f, 0.018f, 0.018f, 0.008f, 0.10f, 0.10f, 0.12f)
        // Eyebrows
        mb.addBox(-0.046f, 0.270f, 0.129f, 0.048f, 0.014f, 0.018f, hairR * 0.8f, hairG * 0.8f, hairB * 0.8f)
        mb.addBox(0.046f, 0.270f, 0.129f, 0.048f, 0.014f, 0.018f, hairR * 0.8f, hairG * 0.8f, hairB * 0.8f)

        // Natural mouth line
        mb.addBox(0f, 0.155f, 0.122f, 0.056f, 0.012f, 0.016f, skinR * 0.72f, skinG * 0.56f, skinB * 0.55f)

        // Facial hair / beard stubble for rugged male characters
        if (hasBeard && isMale) {
            val beardR = (hairR * 0.85f + skinR * 0.15f)
            val beardG = (hairG * 0.85f + skinG * 0.15f)
            val beardB = (hairB * 0.85f + skinB * 0.15f)
            mb.addTaperedBox(0f, 0.138f, 0.045f, 0.236f, 0.162f, 0.082f, 0.205f, 0.165f, beardR, beardG, beardB)
            mb.addBox(0f, 0.170f, 0.126f, 0.070f, 0.014f, 0.018f, beardR, beardG, beardB)
        }

        if (hasHoodUp) {
            // Sculpted urban pullover hood framing face + draped sides & back cowl
            mb.addEllipsoid(0f, 0.285f, -0.045f, headWidth + 0.036f, 0.155f, 0.162f, 6, 10, hoodR, hoodG, hoodB)
            mb.addBox(-headWidth - 0.024f, 0.20f, 0.02f, 0.042f, 0.24f, 0.18f, hoodR * 0.94f, hoodG * 0.94f, hoodB * 0.94f)
            mb.addBox(headWidth + 0.024f, 0.20f, 0.02f, 0.042f, 0.24f, 0.18f, hoodR * 0.94f, hoodG * 0.94f, hoodB * 0.94f)
            mb.addBox(0f, 0.17f, -0.135f, headWidth * 2.1f, 0.25f, 0.08f, hoodR * 0.88f, hoodG * 0.88f, hoodB * 0.88f)
            // Front hair peeking under hood brim
            mb.addBox(0f, 0.345f, 0.07f, 0.16f, 0.038f, 0.08f, hairR, hairG, hairB)
        } else {
            // Hairstyles
            when (hairStyle) {
                1 -> { // Rugged masculine textured top + side fade
                    mb.addEllipsoid(0f, 0.340f, -0.01f, 0.136f, 0.068f, 0.145f, 5, 10, hairR, hairG, hairB)
                    mb.addBox(0f, 0.355f, 0.04f, 0.18f, 0.055f, 0.15f, hairR * 1.08f, hairG * 1.08f, hairB * 1.08f)
                    mb.addBox(0f, 0.27f, -0.118f, 0.23f, 0.15f, 0.06f, hairR, hairG, hairB)
                }
                3 -> { // Female fuller crown + back ponytail
                    mb.addEllipsoid(0f, 0.325f, -0.02f, 0.134f, 0.075f, 0.148f, 5, 10, hairR, hairG, hairB)
                    mb.addBox(0f, 0.24f, -0.115f, 0.22f, 0.20f, 0.08f, hairR, hairG, hairB)
                    mb.addTaperedCylinder(0f, 0.15f, -0.165f, 0.048f, 0.032f, 0.22f, 6, hairR * 0.92f, hairG * 0.92f, hairB * 0.92f)
                }
                4 -> { // Baseball cap + hair under cap
                    mb.addEllipsoid(0f, 0.325f, -0.01f, 0.140f, 0.065f, 0.148f, 5, 10, 0.14f, 0.16f, 0.20f)
                    mb.addBox(0f, 0.305f, 0.145f, 0.17f, 0.022f, 0.12f, 0.12f, 0.14f, 0.18f)
                    mb.addBox(0f, 0.25f, -0.12f, 0.21f, 0.12f, 0.05f, hairR, hairG, hairB)
                }
                else -> { // Clean short masculine hair
                    mb.addEllipsoid(0f, 0.332f, -0.015f, 0.134f, 0.058f, 0.142f, 5, 10, hairR, hairG, hairB)
                    mb.addBox(0f, 0.265f, -0.115f, 0.22f, 0.14f, 0.055f, hairR, hairG, hairB)
                }
            }
        }
        return mb.upload()
    }

    /**
     * Realistic tapered human torso: broad shoulders for male build, open jacket lapels over inner tee/hoodie,
     * optional sculpted draped hoodie cowl + front pocket & drawstrings, belt & buckle.
     */
    fun buildRealisticTorso(
        jacketR: Float, jacketG: Float, jacketB: Float,
        shirtR: Float, shirtG: Float, shirtB: Float,
        isMale: Boolean = true,
        hasHoodie: Boolean = false
    ): GpuMesh {
        val mb = MeshBuilder()
        val shoulderW = if (isMale) 0.50f else 0.42f
        val waistW = if (isMale) 0.38f else 0.33f
        val chestD = if (isMale) 0.24f else 0.21f
        val waistD = 0.20f

        // Tapered muscular/anatomical core (inner shirt/hoodie layer visible at front chest)
        mb.addTaperedBox(0f, 0.34f, 0.015f, shoulderW * 0.72f, waistW * 0.85f, 0.60f, chestD * 0.96f, waistD, shirtR, shirtG, shirtB)

        // Open jacket left & right front panels + full back
        mb.addTaperedBox(-shoulderW * 0.30f, 0.34f, 0.028f, shoulderW * 0.38f, waistW * 0.42f, 0.60f, chestD * 0.92f, waistD * 0.95f, jacketR, jacketG, jacketB)
        mb.addTaperedBox(shoulderW * 0.30f, 0.34f, 0.028f, shoulderW * 0.38f, waistW * 0.42f, 0.60f, chestD * 0.92f, waistD * 0.95f, jacketR, jacketG, jacketB)
        mb.addTaperedBox(0f, 0.34f, -0.045f, shoulderW, waistW, 0.60f, chestD * 0.68f, waistD * 0.70f, jacketR * 0.95f, jacketG * 0.95f, jacketB * 0.95f)

        // Collar & shoulder pads
        mb.addBox(-0.10f, 0.625f, -0.01f, 0.14f, 0.055f, 0.21f, jacketR * 0.90f, jacketG * 0.90f, jacketB * 0.90f)
        mb.addBox(0.10f, 0.625f, -0.01f, 0.14f, 0.055f, 0.21f, jacketR * 0.90f, jacketG * 0.90f, jacketB * 0.90f)

        if (hasHoodie) {
            // Draped resting hood collar at upper back + drawstrings + kangaroo pocket
            mb.addTaperedBox(0f, 0.61f, -0.135f, 0.30f, 0.24f, 0.14f, 0.14f, 0.10f, shirtR * 0.92f, shirtG * 0.92f, shirtB * 0.92f)
            mb.addBox(-0.045f, 0.50f, 0.126f, 0.015f, 0.18f, 0.015f, 0.88f, 0.88f, 0.90f)
            mb.addBox(0.045f, 0.50f, 0.126f, 0.015f, 0.18f, 0.015f, 0.88f, 0.88f, 0.90f)
            mb.addBox(0f, 0.16f, 0.112f, 0.26f, 0.14f, 0.03f, shirtR * 0.88f, shirtG * 0.88f, shirtB * 0.88f)
        }

        // Belt & metallic buckle
        mb.addBox(0f, 0.04f, 0f, waistW + 0.03f, 0.065f, waistD + 0.03f, 0.07f, 0.06f, 0.06f)
        mb.addBox(0f, 0.04f, waistD * 0.5f + 0.02f, 0.08f, 0.052f, 0.02f, 0.78f, 0.80f, 0.84f)
        return mb.upload()
    }

    /**
     * Realistic arm: shoulder/sleeve tapering to cuff + skin-toned forearm/hand.
     */
    fun buildRealisticUpperArm(
        sleeveR: Float, sleeveG: Float, sleeveB: Float,
        isMale: Boolean = true
    ): GpuMesh {
        val mb = MeshBuilder()
        val rTop = if (isMale) 0.072f else 0.058f
        val rMid = if (isMale) 0.058f else 0.048f
        // Rounded shoulder & elbow joint caps prevent seam gaps during natural swing & aiming
        mb.addEllipsoid(0f, 0f, 0f, rTop, rTop, rTop, 6, 8, sleeveR, sleeveG, sleeveB)
        mb.addTaperedCylinder(0f, -0.13f, 0f, rTop, rMid, 0.26f, 8, sleeveR, sleeveG, sleeveB)
        mb.addEllipsoid(0f, -0.26f, 0f, rMid * 0.98f, rMid * 0.98f, rMid * 0.98f, 5, 8, sleeveR * 0.95f, sleeveG * 0.95f, sleeveB * 0.95f)
        return mb.upload()
    }

    fun buildRealisticForearm(
        sleeveR: Float, sleeveG: Float, sleeveB: Float,
        skinR: Float, skinG: Float, skinB: Float,
        isMale: Boolean = true
    ): GpuMesh {
        val mb = MeshBuilder()
        val rMid = if (isMale) 0.056f else 0.046f
        // Lower sleeve tapering to cuff
        mb.addTaperedCylinder(0f, -0.075f, 0f, rMid, rMid * 0.86f, 0.15f, 8, sleeveR, sleeveG, sleeveB)
        // Exposed forearm/wrist + sculpted hand
        mb.addTaperedCylinder(0f, -0.185f, 0f, rMid * 0.80f, rMid * 0.68f, 0.08f, 7, skinR, skinG, skinB)
        mb.addBox(0f, -0.255f, 0.01f, rMid * 1.50f, 0.10f, rMid * 1.25f, skinR * 0.96f, skinG * 0.95f, skinB * 0.95f)
        return mb.upload()
    }

    fun buildRealisticThigh(
        pantsR: Float, pantsG: Float, pantsB: Float,
        isMale: Boolean = true
    ): GpuMesh {
        val mb = MeshBuilder()
        val rTop = if (isMale) 0.094f else 0.080f
        val rKnee = if (isMale) 0.078f else 0.066f
        mb.addEllipsoid(0f, 0f, 0f, rTop * 0.96f, rTop * 0.96f, rTop * 0.96f, 6, 8, pantsR, pantsG, pantsB)
        mb.addTaperedCylinder(0f, -0.165f, 0f, rTop, rKnee, 0.33f, 8, pantsR, pantsG, pantsB)
        mb.addEllipsoid(0f, -0.33f, 0f, rKnee * 1.02f, rKnee * 1.02f, rKnee * 1.02f, 5, 8, pantsR * 0.94f, pantsG * 0.94f, pantsB * 0.94f)
        return mb.upload()
    }

    fun buildRealisticShinBoot(
        pantsR: Float, pantsG: Float, pantsB: Float,
        shoeR: Float, shoeG: Float, shoeB: Float,
        isMale: Boolean = true
    ): GpuMesh {
        val mb = MeshBuilder()
        val rKnee = if (isMale) 0.077f else 0.065f
        val rAnkle = if (isMale) 0.066f else 0.056f
        // Lower pant leg tapering to ankle
        mb.addTaperedCylinder(0f, -0.13f, 0f, rKnee, rAnkle, 0.26f, 8, pantsR, pantsG, pantsB)
        // Boot / sneaker upper + forward toe box + dark sole (bottom sits cleanly at -0.36f)
        mb.addBox(0f, -0.295f, 0.032f, rAnkle * 2.02f, 0.09f, 0.22f, shoeR, shoeG, shoeB)
        mb.addBox(0f, -0.348f, 0.036f, rAnkle * 2.12f, 0.025f, 0.235f, 0.06f, 0.06f, 0.07f)
        return mb.upload()
    }

    fun buildShadowBlob(): GpuMesh {
        val mb = MeshBuilder()
        val segs = 16
        val rad = 0.5f
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * 6.28318f
            val a1 = ((i + 1).toFloat() / segs) * 6.28318f
            mb.addTri(
                0f, 0.02f, 0f,
                cos(a1) * rad, 0.02f, sin(a1) * rad,
                cos(a0) * rad, 0.02f, sin(a0) * rad,
                0f, 1f, 0f,
                0.01f, 0.01f, 0.02f, 0.62f, 0f
            )
        }
        return mb.upload()
    }
}
