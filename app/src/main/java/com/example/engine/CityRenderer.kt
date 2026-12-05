package com.example.engine

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.ai.NpcActor
import com.example.ai.NpcAiState
import com.example.model.GameControlMode
import com.example.model.GraphicsQuality
import com.example.model.Vec3
import com.example.model.WeaponType
import com.example.vehicle.ChassisModule
import com.example.vehicle.VehiclePhysicsController
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class CityRenderer(
    private val simulation: CitySimulation,
    private val onCutsceneTick: (Float) -> Unit,
    private val onHudFrameTick: (Int) -> Unit
) : GLSurfaceView.Renderer {

    private var program = 0
    private var uMVP = 0
    private var uModel = 0
    private var uNormal = 0
    private var uCamPos = 0
    private var uSunDir = 0
    private var uSunColor = 0
    private var uSkyColor = 0
    private var uGroundColor = 0
    private var uFogColor = 0
    private var uFogStart = 0
    private var uFogEnd = 0
    private var uColorTint = 0
    private var uNightFactor = 0
    private var uTime = 0
    private var uMaterialMode = 0
    private var elapsedRenderSec = 0f

    // Meshes
    private lateinit var unitCube: GpuMesh
    private lateinit var skyDome: GpuMesh
    private lateinit var shadowBlob: GpuMesh
    private lateinit var roadGround: GpuMesh
    private lateinit var oceanSouth: GpuMesh
    private lateinit var oceanWest: GpuMesh

    private lateinit var skyCrimson: GpuMesh
    private lateinit var skyCyan: GpuMesh
    private lateinit var skyAmber: GpuMesh
    private lateinit var warehouseMesh: GpuMesh
    private lateinit var villaMesh: GpuMesh
    private lateinit var hoodCrimsonMesh: GpuMesh
    private lateinit var hoodCyanMesh: GpuMesh
    private lateinit var harborPierMesh: GpuMesh
    private lateinit var bankMesh: GpuMesh
    private lateinit var weaponShopMesh: GpuMesh
    private lateinit var carShopMesh: GpuMesh
    private lateinit var containerRed: GpuMesh
    private lateinit var containerCyan: GpuMesh
    private lateinit var treeMesh: GpuMesh
    private lateinit var palmTreeMesh: GpuMesh
    private lateinit var celestialDiscMesh: GpuMesh
    private lateinit var streetLampMesh: GpuMesh
    private lateinit var weaponPropMesh: GpuMesh
    private val weaponMeshes = mutableMapOf<WeaponType, GpuMesh>()
    private lateinit var rampMesh: GpuMesh
    private lateinit var barrelMesh: GpuMesh
    private lateinit var crateMesh: GpuMesh

    // Modular Vehicles: (paintShellMesh, trimGlassLightsMesh)
    private val carChassisMeshes = mutableMapOf<Int, Pair<GpuMesh, GpuMesh>>()
    private lateinit var wheelMesh: GpuMesh
    private lateinit var spoilerMesh: GpuMesh

    // Articulated Realistic Human Characters (indexed by outfit archetype)
    private data class CharacterRigMeshes(
        val head: GpuMesh,
        val torso: GpuMesh,
        val upperArm: GpuMesh,
        val forearm: GpuMesh,
        val thigh: GpuMesh,
        val shinBoot: GpuMesh,
        val isMale: Boolean
    )
    private val characterRigs = mutableMapOf<Int, CharacterRigMeshes>()

    // Matrices
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val normalMatrix = FloatArray(9)

    private var smoothCamPos = Vec3(0f, 6f, -18f)
    private var smoothCamLook = Vec3(0f, 1f, 0f)

    private var lastFrameNs = System.nanoTime()
    private var fpsAccumTime = 0f
    private var fpsFrames = 0
    private var currentFps = 60
    private var hudPushTimer = 0f

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)

        program = Shaders.compileProgram()
        uMVP = GLES30.glGetUniformLocation(program, "uMVPMatrix")
        uModel = GLES30.glGetUniformLocation(program, "uModelMatrix")
        uNormal = GLES30.glGetUniformLocation(program, "uNormalMatrix")
        uCamPos = GLES30.glGetUniformLocation(program, "uCameraPos")
        uSunDir = GLES30.glGetUniformLocation(program, "uSunDir")
        uSunColor = GLES30.glGetUniformLocation(program, "uSunColor")
        uSkyColor = GLES30.glGetUniformLocation(program, "uSkyColor")
        uGroundColor = GLES30.glGetUniformLocation(program, "uGroundColor")
        uFogColor = GLES30.glGetUniformLocation(program, "uFogColor")
        uFogStart = GLES30.glGetUniformLocation(program, "uFogStart")
        uFogEnd = GLES30.glGetUniformLocation(program, "uFogEnd")
        uColorTint = GLES30.glGetUniformLocation(program, "uColorTint")
        uNightFactor = GLES30.glGetUniformLocation(program, "uNightFactor")
        uTime = GLES30.glGetUniformLocation(program, "uTime")
        uMaterialMode = GLES30.glGetUniformLocation(program, "uMaterialMode")

        buildMeshes()
    }

    private fun buildMeshes() {
        unitCube = MeshFactory.buildUnitCube()
        skyDome = MeshFactory.buildSkyDome()
        shadowBlob = MeshFactory.buildShadowBlob()
        roadGround = MeshFactory.buildGroundTile(1100f, 0.11f, 0.12f, 0.15f)
        oceanSouth = MeshFactory.buildGroundTile(960f, 0.04f, 0.22f, 0.38f)
        oceanWest = MeshFactory.buildGroundTile(760f, 0.04f, 0.22f, 0.38f)

        skyCrimson = MeshFactory.buildSkyscraper(11, 1.0f, 0.18f, 0.34f)
        skyCyan = MeshFactory.buildSkyscraper(14, 0.05f, 0.88f, 1.0f)
        skyAmber = MeshFactory.buildSkyscraper(9, 1.0f, 0.72f, 0.06f)
        warehouseMesh = MeshFactory.buildIndustrialWarehouse()
        villaMesh = MeshFactory.buildVilla()
        hoodCrimsonMesh = MeshFactory.buildHoodBuilding(0.95f, 0.18f, 0.34f)
        hoodCyanMesh = MeshFactory.buildHoodBuilding(0.05f, 0.86f, 0.98f)
        harborPierMesh = MeshFactory.buildHarborPier()
        bankMesh = MeshFactory.buildBankBuilding()
        weaponShopMesh = MeshFactory.buildWeaponShopBuilding()
        carShopMesh = MeshFactory.buildCarShopBuilding()
        containerRed = MeshFactory.buildShippingContainer(0.75f, 0.16f, 0.18f)
        containerCyan = MeshFactory.buildShippingContainer(0.08f, 0.58f, 0.72f)
        treeMesh = MeshFactory.buildTree()
        palmTreeMesh = MeshFactory.buildPalmTree()
        celestialDiscMesh = MeshFactory.buildCelestialDisc()
        streetLampMesh = MeshFactory.buildStreetLamp()
        weaponPropMesh = MeshFactory.buildWeaponProp(0)
        weaponMeshes[WeaponType.PISTOL] = weaponPropMesh
        weaponMeshes[WeaponType.SMG] = MeshFactory.buildWeaponProp(1)
        weaponMeshes[WeaponType.SHOTGUN] = MeshFactory.buildWeaponProp(2)
        weaponMeshes[WeaponType.CARBINE] = MeshFactory.buildWeaponProp(3)
        rampMesh = MeshFactory.buildStuntRamp()
        barrelMesh = MeshFactory.buildExplosiveBarrel()
        crateMesh = MeshFactory.buildLootCrate()

        // Cars split into metallic paint shell + trim/glass/lights so paint never tints glass or headlights
        for (chassis in ChassisModule.entries) {
            carChassisMeshes[chassis.styleIndex] = MeshFactory.buildCarMeshes(chassis.styleIndex)
        }
        wheelMesh = MeshFactory.buildWheel()
        spoilerMesh = MeshFactory.buildSpoiler()

        // 0: Main Protagonist Charles — Rugged athletic man (short dark hair, beard stubble, leather jacket over grey tee, jeans, boots)
        characterRigs[0] = createRig(
            skin = Triple(0.86f, 0.69f, 0.57f), hair = Triple(0.11f, 0.10f, 0.10f),
            jacket = Triple(0.16f, 0.17f, 0.21f), shirt = Triple(0.56f, 0.58f, 0.62f),
            pants = Triple(0.14f, 0.19f, 0.29f), shoe = Triple(0.10f, 0.09f, 0.09f),
            isMale = true, hasBeard = true, hairStyle = 1
        )
        // 1: Marcus 'The Broker' — Tailored charcoal suit, crisp shirt, neatly trimmed beard
        characterRigs[1] = createRig(
            skin = Triple(0.58f, 0.41f, 0.31f), hair = Triple(0.07f, 0.07f, 0.08f),
            jacket = Triple(0.14f, 0.14f, 0.18f), shirt = Triple(0.90f, 0.88f, 0.84f),
            pants = Triple(0.12f, 0.12f, 0.15f), shoe = Triple(0.08f, 0.07f, 0.07f),
            isMale = true, hasBeard = true, hairStyle = 0
        )
        // 2: Elena 'Viper' — Mechanic jacket, ponytail, realistic facial features
        characterRigs[2] = createRig(
            skin = Triple(0.88f, 0.72f, 0.60f), hair = Triple(0.18f, 0.12f, 0.10f),
            jacket = Triple(0.14f, 0.26f, 0.36f), shirt = Triple(0.88f, 0.90f, 0.92f),
            pants = Triple(0.16f, 0.22f, 0.32f), shoe = Triple(0.18f, 0.18f, 0.22f),
            isMale = false, hasBeard = false, hairStyle = 3
        )
        // 3: Sgt. Vance & Syndicate Enforcers — Tactical armored vest & rugged male build
        characterRigs[3] = createRig(
            skin = Triple(0.76f, 0.59f, 0.48f), hair = Triple(0.15f, 0.14f, 0.14f),
            jacket = Triple(0.16f, 0.18f, 0.20f), shirt = Triple(0.26f, 0.22f, 0.22f),
            armSleeve = Triple(0.22f, 0.23f, 0.25f),
            pants = Triple(0.14f, 0.15f, 0.17f), shoe = Triple(0.08f, 0.08f, 0.09f),
            isMale = true, hasBeard = true, hairStyle = 0
        )
        // 4: Kai 'Whisper' — Street cap & olive bomber jacket
        characterRigs[4] = createRig(
            skin = Triple(0.82f, 0.65f, 0.52f), hair = Triple(0.12f, 0.10f, 0.09f),
            jacket = Triple(0.16f, 0.28f, 0.22f), shirt = Triple(0.82f, 0.84f, 0.82f),
            pants = Triple(0.15f, 0.16f, 0.20f), shoe = Triple(0.84f, 0.84f, 0.86f),
            isMale = true, hasBeard = false, hairStyle = 4
        )
        // 5..8: Diverse Real-Life City Civilians (Men & Women in street fashion)
        characterRigs[5] = createRig(
            skin = Triple(0.87f, 0.70f, 0.58f), hair = Triple(0.34f, 0.22f, 0.12f),
            jacket = Triple(0.26f, 0.42f, 0.64f), shirt = Triple(0.90f, 0.90f, 0.92f),
            pants = Triple(0.22f, 0.24f, 0.30f), shoe = Triple(0.88f, 0.88f, 0.88f),
            isMale = true, hasBeard = false, hairStyle = 1
        )
        characterRigs[6] = createRig(
            skin = Triple(0.72f, 0.54f, 0.42f), hair = Triple(0.10f, 0.08f, 0.08f),
            jacket = Triple(0.68f, 0.34f, 0.28f), shirt = Triple(0.94f, 0.90f, 0.86f),
            pants = Triple(0.16f, 0.18f, 0.24f), shoe = Triple(0.18f, 0.16f, 0.16f),
            isMale = false, hasBeard = false, hairStyle = 3
        )
        characterRigs[7] = createRig(
            skin = Triple(0.64f, 0.46f, 0.35f), hair = Triple(0.08f, 0.08f, 0.09f),
            jacket = Triple(0.22f, 0.14f, 0.18f), shirt = Triple(0.26f, 0.16f, 0.20f),
            pants = Triple(0.14f, 0.14f, 0.16f), shoe = Triple(0.22f, 0.18f, 0.14f),
            isMale = true, hasBeard = true, hairStyle = 4, hasHoodUp = true, hasHoodieTorso = true
        )
        characterRigs[8] = createRig(
            skin = Triple(0.90f, 0.75f, 0.64f), hair = Triple(0.52f, 0.38f, 0.20f),
            jacket = Triple(0.18f, 0.36f, 0.42f), shirt = Triple(0.24f, 0.54f, 0.48f),
            pants = Triple(0.18f, 0.24f, 0.36f), shoe = Triple(0.92f, 0.90f, 0.88f),
            isMale = false, hasBeard = false, hairStyle = 3, hasHoodUp = false, hasHoodieTorso = true
        )
        // 9: Protagonist Charles (Hood Up Stealth / Street Hoodie Outfit)
        characterRigs[9] = createRig(
            skin = Triple(0.86f, 0.69f, 0.57f), hair = Triple(0.11f, 0.10f, 0.10f),
            jacket = Triple(0.15f, 0.16f, 0.20f), shirt = Triple(0.22f, 0.24f, 0.28f),
            pants = Triple(0.12f, 0.15f, 0.22f), shoe = Triple(0.08f, 0.08f, 0.09f),
            isMale = true, hasBeard = true, hairStyle = 1, hasHoodUp = true, hasHoodieTorso = true
        )
        // 10: Hooded Street Crew Civilian
        characterRigs[10] = createRig(
            skin = Triple(0.78f, 0.60f, 0.46f), hair = Triple(0.12f, 0.10f, 0.09f),
            jacket = Triple(0.14f, 0.32f, 0.42f), shirt = Triple(0.18f, 0.38f, 0.48f),
            pants = Triple(0.14f, 0.16f, 0.20f), shoe = Triple(0.88f, 0.88f, 0.90f),
            isMale = true, hasBeard = true, hairStyle = 0, hasHoodUp = true, hasHoodieTorso = true
        )
    }

    private fun createRig(
        skin: Triple<Float, Float, Float>,
        hair: Triple<Float, Float, Float>,
        jacket: Triple<Float, Float, Float>,
        shirt: Triple<Float, Float, Float>,
        armSleeve: Triple<Float, Float, Float> = jacket,
        pants: Triple<Float, Float, Float>,
        shoe: Triple<Float, Float, Float>,
        isMale: Boolean,
        hasBeard: Boolean,
        hairStyle: Int,
        hasHoodUp: Boolean = false,
        hasHoodieTorso: Boolean = false
    ): CharacterRigMeshes {
        return CharacterRigMeshes(
            head = MeshFactory.buildRealisticHead(
                skin.first, skin.second, skin.third,
                hair.first, hair.second, hair.third,
                isMale = isMale, hasBeard = hasBeard, hairStyle = hairStyle,
                hasHoodUp = hasHoodUp, hoodR = jacket.first, hoodG = jacket.second, hoodB = jacket.third
            ),
            torso = MeshFactory.buildRealisticTorso(
                jacket.first, jacket.second, jacket.third,
                shirt.first, shirt.second, shirt.third,
                isMale = isMale, hasHoodie = hasHoodieTorso
            ),
            upperArm = MeshFactory.buildRealisticUpperArm(armSleeve.first, armSleeve.second, armSleeve.third, isMale),
            forearm = MeshFactory.buildRealisticForearm(armSleeve.first, armSleeve.second, armSleeve.third, skin.first, skin.second, skin.third, isMale),
            thigh = MeshFactory.buildRealisticThigh(pants.first, pants.second, pants.third, isMale),
            shinBoot = MeshFactory.buildRealisticShinBoot(pants.first, pants.second, pants.third, shoe.first, shoe.second, shoe.third, isMale),
            isMale = isMale
        )
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / maxOf(1, height).toFloat()
        Matrix.perspectiveM(projMatrix, 0, 58f, aspect, 0.5f, 680f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val nowNs = System.nanoTime()
        val rawDt = ((nowNs - lastFrameNs) / 1_000_000_000.0).toFloat().coerceIn(0.004f, 0.05f)
        lastFrameNs = nowNs
        elapsedRenderSec += rawDt

        // FPS Calculation
        fpsAccumTime += rawDt
        fpsFrames++
        if (fpsAccumTime >= 0.5f) {
            currentFps = (fpsFrames / fpsAccumTime).toInt()
            fpsAccumTime = 0f
            fpsFrames = 0
        }

        // Advance simulation & cutscenes
        if (simulation.cutsceneDirector.isPlaying) {
            onCutsceneTick(rawDt)
        } else {
            simulation.step(rawDt, currentFps)
        }

        hudPushTimer += rawDt
        if (hudPushTimer >= 0.08f) {
            hudPushTimer = 0f
            onHudFrameTick(currentFps)
        }

        renderScene()
    }

    private fun renderScene() {
        val quality: GraphicsQuality
        val timeHours: Float
        val camPos: Vec3
        val camLook: Vec3
        val playerPos: Vec3
        val playerYaw: Float
        val playerWalk: Float
        val playerSpeed: Float
        val controlMode: GameControlMode
        val outfitR: Float
        val outfitG: Float
        val outfitB: Float
        val activeMissionPos: Vec3?

        val playerWeapon: WeaponType
        val recoilKick: Float

        synchronized(simulation.lock) {
            quality = simulation.graphicsQuality
            timeHours = simulation.timeOfDayHours
            playerPos = simulation.playerPos
            playerYaw = simulation.playerYawDeg
            playerWalk = simulation.playerWalkCycle
            playerSpeed = simulation.playerMoveSpeed
            controlMode = simulation.controlMode
            outfitR = simulation.equippedOutfit.accentColor.first
            outfitG = simulation.equippedOutfit.accentColor.second
            outfitB = simulation.equippedOutfit.accentColor.third
            activeMissionPos = simulation.activeMission?.targetPos
            playerWeapon = simulation.equippedWeapon
            val sinceFireMs = System.currentTimeMillis() - simulation.lastFireTimeMs
            recoilKick = if (sinceFireMs in 0..220L) (1f - sinceFireMs / 220f) else 0f

            if (simulation.cutsceneDirector.isPlaying) {
                camPos = simulation.cutsceneDirector.currentCamPos
                camLook = simulation.cutsceneDirector.currentLookAt
                smoothCamPos = camPos
                smoothCamLook = camLook
            } else {
                val targetCamDist = if (controlMode == GameControlMode.DRIVING) {
                    8.8f + (simulation.activeVehicle.speedKmh / 90f).coerceAtMost(3.6f)
                } else 5.8f
                val baseHeight = if (controlMode == GameControlMode.DRIVING) 1.35f else 1.45f

                val yawForCam = if (controlMode == GameControlMode.DRIVING) {
                    simulation.activeVehicle.yawDeg + simulation.cameraYawDeg
                } else {
                    simulation.cameraYawDeg
                }
                val yawRad = Math.toRadians(yawForCam.toDouble()).toFloat()
                val pitchRad = Math.toRadians(simulation.cameraPitchDeg.coerceIn(-8f, 64f).toDouble()).toFloat()
                val horizDist = targetCamDist * cos(pitchRad).coerceAtLeast(0.18f)
                val vertHeight = baseHeight + targetCamDist * sin(pitchRad)
                val desiredPos = Vec3(
                    playerPos.x - sin(yawRad) * horizDist,
                    (playerPos.y + vertHeight).coerceAtLeast(playerPos.y + 0.75f),
                    playerPos.z - cos(yawRad) * horizDist
                )
                val desiredLook = playerPos + Vec3(0f, if (controlMode == GameControlMode.DRIVING) 1.05f else 1.35f, 0f)
                val lerpFactor = if (controlMode == GameControlMode.DRIVING) 0.18f else 0.28f
                smoothCamPos = smoothCamPos.lerp(desiredPos, lerpFactor)
                smoothCamLook = smoothCamLook.lerp(desiredLook, 0.34f)
                camPos = smoothCamPos
                camLook = smoothCamLook
            }
        }

        // Compute rich 4-phase Day/Night Cycle & orbiting Sun/Moon arc from timeOfDayHours
        val sunOrbitRad = ((timeHours - 6f) / 24f) * 6.28318f
        val sunHeight = sin(sunOrbitRad) // +1 at noon (12h), 0 at 6h/18h, -1 at midnight (0h)
        val sunHoriz = cos(sunOrbitRad)  // +1 at dawn (6h), -1 at dusk (18h)
        val dayT = (sunHeight * 0.5f + 0.5f).coerceIn(0f, 1f)
        val nightFactor = (1f - (sunHeight * 1.45f + 0.35f).coerceIn(0f, 1f)).coerceIn(0f, 1f)
        val twilightFactor = (1f - abs(sunHeight) * 2.8f).coerceIn(0f, 1f)

        val skyR = 0.05f + dayT * 0.32f + twilightFactor * 0.38f
        val skyG = 0.05f + dayT * 0.54f + twilightFactor * 0.16f
        val skyB = 0.14f + dayT * 0.72f + twilightFactor * 0.06f
        val fogR = 0.07f + dayT * 0.28f + twilightFactor * 0.32f
        val fogG = 0.06f + dayT * 0.42f + twilightFactor * 0.14f
        val fogB = 0.15f + dayT * 0.54f + twilightFactor * 0.08f

        val sunDirX = sunHoriz * 0.78f
        val sunDirY = if (sunHeight >= 0f) maxOf(0.12f, sunHeight) else maxOf(0.18f, -sunHeight * 0.65f)
        val sunDirZ = 0.42f

        val sunColR = 0.42f + dayT * 0.58f + twilightFactor * 0.24f
        val sunColG = 0.45f + dayT * 0.50f - twilightFactor * 0.06f
        val sunColB = 0.68f + dayT * 0.26f - twilightFactor * 0.28f

        GLES30.glClearColor(skyR, skyG, skyB, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        Matrix.setLookAtM(
            viewMatrix, 0,
            camPos.x, camPos.y, camPos.z,
            camLook.x, camLook.y, camLook.z,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        GLES30.glUseProgram(program)
        GLES30.glUniform3f(uCamPos, camPos.x, camPos.y, camPos.z)
        GLES30.glUniform3f(uSunDir, sunDirX, sunDirY, sunDirZ)
        GLES30.glUniform3f(uSunColor, sunColR, sunColG, sunColB)
        GLES30.glUniform3f(uSkyColor, skyR * 1.15f, skyG * 1.15f, skyB * 1.2f)
        GLES30.glUniform3f(uGroundColor, 0.12f + dayT * 0.14f, 0.12f + dayT * 0.13f, 0.16f + dayT * 0.10f)
        GLES30.glUniform3f(uFogColor, fogR, fogG, fogB)
        GLES30.glUniform1f(uFogStart, quality.drawDistance * 0.44f)
        GLES30.glUniform1f(uFogEnd, quality.drawDistance)
        GLES30.glUniform1f(uNightFactor, nightFactor)
        GLES30.glUniform1f(uTime, elapsedRenderSec)
        GLES30.glUniform3f(uColorTint, 1f, 1f, 1f)

        // 0. Atmospheric Sky Gradient Dome + Orbiting Sun & Moon (drawn behind world)
        GLES30.glDepthMask(false)
        GLES30.glUniform1i(uMaterialMode, 0)
        val skyTintR = 0.28f + dayT * 0.62f + twilightFactor * 0.42f
        val skyTintG = 0.26f + dayT * 0.72f + twilightFactor * 0.14f
        val skyTintB = 0.48f + dayT * 0.56f
        drawMesh(skyDome, camPos.x, 0f, camPos.z, 0f, 1f, 1f, 1f, skyTintR, skyTintG, skyTintB)

        // Visible Sun during day/dawn/sunset, visible glowing Moon at night
        val skyDist = 380f
        if (sunHeight > -0.15f) {
            val sx = camPos.x + sunHoriz * skyDist * 0.85f
            val sy = (sunHeight * 240f).coerceAtLeast(-25f)
            val sz = camPos.z + 150f
            drawMesh(celestialDiscMesh, sx, sy, sz, 0f, 18f, 18f, 18f, 1.0f, 0.88f - twilightFactor * 0.35f, 0.52f - twilightFactor * 0.32f)
        }
        if (sunHeight < 0.15f) {
            val mx = camPos.x - sunHoriz * skyDist * 0.85f
            val my = (-sunHeight * 225f).coerceAtLeast(-25f)
            val mz = camPos.z + 150f
            drawMesh(celestialDiscMesh, mx, my, mz, 0f, 13f, 13f, 13f, 0.82f, 0.90f, 1.0f)
        }
        GLES30.glDepthMask(true)

        // 1. Ground & District Biomes + Coastal Harbor Ocean Sea (south & west seawalls)
        GLES30.glUniform1i(uMaterialMode, 2)
        drawMesh(roadGround, 0f, -0.02f, 0f, 0f, 1f, 1f, 1f)
        GLES30.glUniform1i(uMaterialMode, 3)
        drawMesh(oceanSouth, 0f, 0.02f, 795f, 0f, 1f, 1f, 1f)
        drawMesh(oceanWest, -695f, 0.02f, 180f, 0f, 1f, 1f, 1f)
        GLES30.glUniform1i(uMaterialMode, 0)

        val drawDistSq = quality.drawDistance * quality.drawDistance

        // Streetlights along main avenues
        drawStreetLamps(camPos, drawDistSq)

        // 2. Buildings, Hoods, Harbor Piers & Living Wind-Swaying Trees (distance culled)
        for (b in WorldMap.buildings) {
            val dx = b.pos.x - camPos.x
            val dz = b.pos.z - camPos.z
            if (dx * dx + dz * dz > drawDistSq) continue
            val matMode = when (b.archetype) {
                BuildingArchetype.SKYSCRAPER_CRIMSON,
                BuildingArchetype.SKYSCRAPER_CYAN,
                BuildingArchetype.SKYSCRAPER_AMBER -> 1
                BuildingArchetype.HOOD_CRIMSON,
                BuildingArchetype.HOOD_CYAN,
                BuildingArchetype.VILLA -> 7
                else -> 0
            }
            GLES30.glUniform1i(uMaterialMode, matMode)
            val mesh = when (b.archetype) {
                BuildingArchetype.SKYSCRAPER_CRIMSON -> skyCrimson
                BuildingArchetype.SKYSCRAPER_CYAN -> skyCyan
                BuildingArchetype.SKYSCRAPER_AMBER -> skyAmber
                BuildingArchetype.WAREHOUSE -> warehouseMesh
                BuildingArchetype.VILLA -> villaMesh
                BuildingArchetype.HOOD_CRIMSON -> hoodCrimsonMesh
                BuildingArchetype.HOOD_CYAN -> hoodCyanMesh
                BuildingArchetype.HARBOR_PIER -> harborPierMesh
                BuildingArchetype.BANK -> bankMesh
                BuildingArchetype.WEAPON_SHOP -> weaponShopMesh
                BuildingArchetype.CAR_SHOP -> carShopMesh
                BuildingArchetype.CONTAINER_RED -> containerRed
                BuildingArchetype.CONTAINER_CYAN -> containerCyan
                BuildingArchetype.TREE -> treeMesh
                BuildingArchetype.PALM_TREE -> palmTreeMesh
            }
            if (b.archetype == BuildingArchetype.TREE || b.archetype == BuildingArchetype.PALM_TREE) {
                val swayDeg = sin(elapsedRenderSec * 1.45f + b.pos.x * 0.19f + b.pos.z * 0.13f) * 2.1f
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, b.pos.x, b.pos.y, b.pos.z)
                Matrix.rotateM(modelMatrix, 0, b.yawDeg, 0f, 1f, 0f)
                Matrix.rotateM(modelMatrix, 0, swayDeg, 0f, 0f, 1f)
                Matrix.scaleM(modelMatrix, 0, b.scaleY, b.scaleY, b.scaleY)
                submitMesh(mesh, 1f, 1f, 1f)
            } else {
                drawMesh(mesh, b.pos.x, b.pos.y, b.pos.z, b.yawDeg, 1f, b.scaleY, 1f)
            }
        }
        GLES30.glUniform1i(uMaterialMode, 0)

        // 3. Stunt Ramps
        for (ramp in WorldMap.ramps) {
            val dx = ramp.pos.x - camPos.x
            val dz = ramp.pos.z - camPos.z
            if (dx * dx + dz * dz > drawDistSq) continue
            drawMesh(rampMesh, ramp.pos.x, ramp.pos.y, ramp.pos.z, ramp.yawDeg, 1f, 1f, 1f)
        }

        // 4. Car Dealership Pads, Weapon Shop Pads & Active Mission Beacon
        for (cs in WorldMap.carShops) {
            drawMesh(unitCube, cs.pos.x, 0.05f, cs.pos.z, 0f, 7f, 0.1f, 7f, 0.0f, 0.9f, 1.0f)
            drawMesh(unitCube, cs.pos.x, 4.5f, cs.pos.z, 0f, 0.45f, 9f, 0.45f, 0.0f, 0.9f, 1.0f)
        }
        for (ws in WorldMap.weaponShops) {
            drawMesh(unitCube, ws.pos.x, 0.05f, ws.pos.z, 0f, 6f, 0.1f, 6f, 1.0f, 0.22f, 0.30f)
            drawMesh(unitCube, ws.pos.x, 4.5f, ws.pos.z, 0f, 0.45f, 9f, 0.45f, 1.0f, 0.22f, 0.30f)
        }
        // Bank Robbery Entrance Zone
        drawMesh(unitCube, WorldMap.bankLocation.x, 0.06f, WorldMap.bankLocation.z, 0f, 6.5f, 0.1f, 5.5f, 0.15f, 0.95f, 0.55f)
        activeMissionPos?.let { mPos ->
            val rotY = (elapsedRenderSec * 55f) % 360f
            drawMesh(unitCube, mPos.x, 9f, mPos.z, rotY, 0.75f, 18f, 0.75f, 1.0f, 0.74f, 0.08f)
        }

        synchronized(simulation.lock) {
            // 5. Interactive Props
            for (prop in simulation.props) {
                if (prop.isDestroyed) continue
                val dx = prop.pos.x - camPos.x
                val dz = prop.pos.z - camPos.z
                if (dx * dx + dz * dz > drawDistSq) continue
                when (prop.type) {
                    InteractivePropType.EXPLOSIVE_BARREL -> drawMesh(barrelMesh, prop.pos.x, prop.pos.y, prop.pos.z, 0f, 1f, 1f, 1f)
                    InteractivePropType.LOOT_CRATE -> drawMesh(crateMesh, prop.pos.x, prop.pos.y, prop.pos.z, 0f, 1f, 1f, 1f)
                    InteractivePropType.TRAFFIC_CONE -> drawMesh(unitCube, prop.pos.x, 0.35f, prop.pos.z, 0f, 0.4f, 0.7f, 0.4f, 1f, 0.42f, 0.05f)
                }
            }

            // 6. Modular Vehicles (Player Car + Traffic)
            drawVehicle(simulation.playerCar)
            if (quality.enableTraffic) {
                for (car in simulation.trafficCars) {
                    val dx = car.pos.x - camPos.x
                    val dz = car.pos.z - camPos.z
                    if (dx * dx + dz * dz <= drawDistSq) {
                        drawVehicle(car)
                    }
                }
            }

            // 7. Protagonist Charles (rugged male on foot, switches to 3D hood rig when hoodie outfit equipped)
            if (controlMode == GameControlMode.ON_FOOT) {
                val charlesRig = if (simulation.equippedOutfit.hasHood) 9 else 0
                drawCharacter(
                    rigIndex = charlesRig,
                    pos = playerPos,
                    yawDeg = playerYaw,
                    walkCycle = playerWalk,
                    moveSpeed = playerSpeed,
                    isAirborne = playerPos.y > WorldMap.getRampHeightAt(playerPos.x, playerPos.z) + 0.15f,
                    isAiming = recoilKick > 0.05f,
                    isSocializing = false,
                    phaseSeed = 0f,
                    tintR = 0.88f + outfitR * 0.22f,
                    tintG = 0.88f + outfitG * 0.22f,
                    tintB = 0.88f + outfitB * 0.22f,
                    weaponType = playerWeapon,
                    recoilKick = recoilKick
                )
            }

            // 8. AI NPCs
            for (npc in simulation.npcs) {
                if (npc.blackboard.health <= 0f) continue
                val dx = npc.pos.x - camPos.x
                val dz = npc.pos.z - camPos.z
                if (dx * dx + dz * dz > drawDistSq) continue
                drawNpc(npc)
            }

            // 9. Particles & Combat Tracers
            for (p in simulation.particles) {
                drawMesh(unitCube, p.pos.x, p.pos.y, p.pos.z, 0f, p.size, p.size, p.size, p.r, p.g, p.b)
            }
            for (t in simulation.tracers) {
                val mid = (t.start + t.end) * 0.5f
                val d = t.end - t.start
                val len = d.length().coerceAtLeast(0.2f)
                val yaw = Math.toDegrees(atan2(d.x.toDouble(), d.z.toDouble())).toFloat()
                drawMesh(unitCube, mid.x, mid.y, mid.z, yaw, 0.12f, 0.12f, len, t.r, t.g, t.b)
            }
        }
    }

    private fun drawStreetLamps(camPos: Vec3, drawDistSq: Float) {
        val baseX = ((camPos.x / 60f).toInt()) * 60f
        val baseZ = ((camPos.z / 60f).toInt()) * 60f
        for (gx in -3..3) {
            val roadX = baseX + gx * 60f
            if (abs(roadX) > 360f) continue
            for (gz in -3..3) {
                val roadZ = baseZ + gz * 60f
                if (abs(roadZ) > 360f) continue
                val lx = roadX - 7.6f
                val lz = roadZ - 7.6f
                val dx = lx - camPos.x
                val dz = lz - camPos.z
                if (dx * dx + dz * dz <= drawDistSq) {
                    drawMesh(streetLampMesh, lx, 0f, lz, 0f, 1f, 1f, 1f)
                }
            }
        }
    }

    private fun drawVehicle(car: VehiclePhysicsController) {
        val build = car.build
        val (r, g, b) = if (car.isPlayerCar) {
            build.chassis.colorRgb
        } else {
            when ((car.id.hashCode() and 0x7FFFFFFF) % 7) {
                0 -> Triple(0.84f, 0.14f, 0.18f)
                1 -> Triple(0.12f, 0.34f, 0.78f)
                2 -> Triple(0.76f, 0.80f, 0.86f)
                3 -> Triple(0.92f, 0.44f, 0.10f)
                4 -> Triple(0.10f, 0.56f, 0.38f)
                5 -> Triple(0.24f, 0.26f, 0.30f)
                else -> Triple(0.90f, 0.70f, 0.14f)
            }
        }
        val (paintMesh, trimMesh) = carChassisMeshes[build.chassis.styleIndex] ?: carChassisMeshes[0]!!
        val rideOffset = build.suspension.rideHeightOffset

        // Ground shadow blob & player car neon underglow
        GLES30.glUniform1i(uMaterialMode, 0)
        drawMesh(shadowBlob, car.pos.x, 0.04f, car.pos.z, car.yawDeg, 2.35f, 1f, 4.75f)
        if (car.isPlayerCar) {
            drawMesh(unitCube, car.pos.x, 0.06f, car.pos.z, car.yawDeg, 1.75f, 0.04f, 3.65f, 0.0f, 0.88f, 1.0f)
        }

        // Car metallic clearcoat body + crisp glass/trim/lights with pitch/roll suspension dynamics
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, car.pos.x, car.pos.y + rideOffset, car.pos.z)
        Matrix.rotateM(modelMatrix, 0, car.yawDeg, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, car.chassisPitchDeg, 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, car.chassisRollDeg, 0f, 0f, 1f)
        GLES30.glUniform1i(uMaterialMode, 6)
        submitMesh(paintMesh, r, g, b)
        GLES30.glUniform1i(uMaterialMode, 0)
        submitMesh(trimMesh, 1f, 1f, 1f)

        // Twin Nitro Exhaust Flames when boosting
        if (car.isNitroActive) {
            val flameLen = 0.75f + 0.25f * sin(elapsedRenderSec * 42f)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, car.pos.x, car.pos.y + rideOffset, car.pos.z)
            Matrix.rotateM(modelMatrix, 0, car.yawDeg, 0f, 1f, 0f)
            Matrix.translateM(modelMatrix, 0, -0.55f, 0.34f, -2.28f - flameLen * 0.5f)
            Matrix.scaleM(modelMatrix, 0, 0.18f, 0.18f, flameLen)
            submitMesh(unitCube, 0.1f, 0.95f, 1.0f)

            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, car.pos.x, car.pos.y + rideOffset, car.pos.z)
            Matrix.rotateM(modelMatrix, 0, car.yawDeg, 0f, 1f, 0f)
            Matrix.translateM(modelMatrix, 0, 0.55f, 0.34f, -2.28f - flameLen * 0.5f)
            Matrix.scaleM(modelMatrix, 0, 0.18f, 0.18f, flameLen)
            submitMesh(unitCube, 0.1f, 0.95f, 1.0f)
        }

        if (build.aero.hasSpoiler) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, car.pos.x, car.pos.y + rideOffset, car.pos.z)
            Matrix.rotateM(modelMatrix, 0, car.yawDeg, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, car.chassisPitchDeg, 1f, 0f, 0f)
            Matrix.rotateM(modelMatrix, 0, car.chassisRollDeg, 0f, 0f, 1f)
            Matrix.translateM(modelMatrix, 0, 0f, 0.85f, -1.95f)
            submitMesh(spoilerMesh, 1f, 1f, 1f)
        }

        // 4 Independent Spinning & Steering Wheels scaled cleanly per vehicle class (Truck/Pickup/SUV/Coupe)
        val styleIdx = build.chassis.styleIndex
        val wheelScale = when (styleIdx) {
            4 -> 1.18f
            3, 5, 6 -> 1.10f
            else -> 1.0f
        }
        val wheelY = 0.39f * wheelScale
        val wheelX = if (styleIdx >= 4) 1.04f else 0.98f
        val wheelZ = when (styleIdx) {
            4 -> 1.50f
            5, 6 -> 1.42f
            else -> 1.38f
        }
        val wheelOffsets = listOf(
            Triple(-wheelX, wheelY, wheelZ),  // Front Left
            Triple(wheelX, wheelY, wheelZ),   // Front Right
            Triple(-wheelX, wheelY, -wheelZ), // Rear Left
            Triple(wheelX, wheelY, -wheelZ)   // Rear Right
        )
        wheelOffsets.forEachIndexed { idx, (wx, wy, wz) ->
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, car.pos.x, car.pos.y, car.pos.z)
            Matrix.rotateM(modelMatrix, 0, car.yawDeg, 0f, 1f, 0f)
            Matrix.translateM(modelMatrix, 0, wx, wy, wz)
            if (idx < 2) {
                Matrix.rotateM(modelMatrix, 0, car.steerVisualDeg, 0f, 1f, 0f)
            }
            Matrix.rotateM(modelMatrix, 0, car.wheelSpinDeg, 1f, 0f, 0f)
            if (wheelScale != 1.0f) {
                Matrix.scaleM(modelMatrix, 0, wheelScale, wheelScale, wheelScale)
            }
            submitMesh(wheelMesh, 1f, 1f, 1f)
        }
    }

    private fun drawNpc(npc: NpcActor) {
        val isAiming = npc.blackboard.currentState == NpcAiState.COMBAT_ATTACK ||
            npc.blackboard.currentState == NpcAiState.COMBAT_STRAFE
        val isSocializing = npc.blackboard.currentState == NpcAiState.SOCIALIZING ||
            npc.blackboard.currentState == NpcAiState.DIALOGUE
        drawCharacter(
            rigIndex = npc.outfitIndex,
            pos = npc.pos,
            yawDeg = npc.yawDeg,
            walkCycle = npc.walkCycle,
            moveSpeed = npc.currentMoveSpeed,
            isAirborne = false,
            isAiming = isAiming,
            isSocializing = isSocializing,
            phaseSeed = (npc.id.hashCode() and 0xFF) * 0.13f,
            tintR = 1f,
            tintG = 1f,
            tintB = 1f,
            weaponType = if (isAiming) WeaponType.PISTOL else null,
            recoilKick = 0f
        )
    }

    private fun drawCharacter(
        rigIndex: Int,
        pos: Vec3,
        yawDeg: Float,
        walkCycle: Float,
        moveSpeed: Float,
        isAirborne: Boolean,
        isAiming: Boolean,
        isSocializing: Boolean,
        phaseSeed: Float,
        tintR: Float,
        tintG: Float,
        tintB: Float,
        weaponType: WeaponType? = null,
        recoilKick: Float = 0f
    ) {
        val rig = characterRigs[rigIndex] ?: characterRigs[5]!!
        val speedBlend = (moveSpeed / 5.4f).coerceIn(0f, 1.45f)
        val isMoving = speedBlend > 0.05f
        val strideSin = sin(walkCycle)
        val strideCos = cos(walkCycle)

        // Realistic biomechanical cadence: pelvis drop/rise twice per stride + smooth forward lean & shoulder twist
        val pelvisBob = if (isAirborne) {
            0.03f
        } else if (isMoving) {
            (abs(strideCos) - 0.5f) * 0.042f * speedBlend.coerceAtMost(1.2f)
        } else {
            sin(elapsedRenderSec * 2.3f + phaseSeed) * 0.010f
        }
        val torsoLeanDeg = when {
            isAirborne -> 10f
            isMoving -> 5.5f + speedBlend * 5.2f
            isAiming -> 4f
            else -> 0f
        }
        val torsoTwistDeg = if (isMoving && !isAiming) strideSin * 7.5f * speedBlend.coerceAtMost(1.2f) else 0f
        val headLookYaw = if (!isMoving && !isAiming) sin(elapsedRenderSec * 0.95f + phaseSeed) * 14f else -torsoTwistDeg * 0.72f
        val socialArmWave = if (isSocializing && !isMoving && !isAiming) sin(elapsedRenderSec * 3.1f + phaseSeed) * 16f - 18f else 0f

        val shoulderX = if (rig.isMale) 0.28f else 0.24f
        val hipX = if (rig.isMale) 0.12f else 0.105f
        val hasFirearm = weaponType != null && weaponType != WeaponType.FISTS
        val isTwoHanded = weaponType == WeaponType.SMG || weaponType == WeaponType.SHOTGUN || weaponType == WeaponType.CARBINE

        drawMesh(shadowBlob, pos.x, pos.y + 0.03f, pos.z, yawDeg, 0.72f, 1f, 0.72f)

        // Torso with athletic lean & natural stride twist
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, pos.x, pos.y + 0.67f + pelvisBob, pos.z)
        Matrix.rotateM(modelMatrix, 0, yawDeg + torsoTwistDeg, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, torsoLeanDeg, 1f, 0f, 0f)
        submitMesh(rig.torso, tintR, tintG, tintB)

        // Head stabilized over torso neck (counter-rotates shoulder twist so gaze stays locked ahead)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, pos.x, pos.y + 1.32f + pelvisBob, pos.z)
        Matrix.rotateM(modelMatrix, 0, yawDeg + torsoTwistDeg + headLookYaw, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, torsoLeanDeg * 0.35f, 1f, 0f, 0f)
        submitMesh(rig.head, 1f, 1f, 1f)

        // Articulated Upper Arms + Bent Elbows / Forearms
        val rightUpperPitch: Float
        val rightElbowFlex: Float
        if (hasFirearm && isAiming) {
            rightUpperPitch = -74f - recoilKick * 12f
            rightElbowFlex = 14f
        } else if (hasFirearm) {
            rightUpperPitch = -42f + strideSin * 9f * speedBlend
            rightElbowFlex = 38f
        } else if (isAiming) {
            rightUpperPitch = -70f
            rightElbowFlex = 18f
        } else if (isAirborne) {
            rightUpperPitch = -36f
            rightElbowFlex = 36f
        } else if (isMoving) {
            rightUpperPitch = strideSin * 28f * speedBlend
            // Elbow flexes further on forward swing (+Z) and opens smoothly on backswing (-Z)
            rightElbowFlex = (16f + maxOf(0f, -strideSin) * 30f * speedBlend).coerceIn(8f, 52f)
        } else if (isSocializing) {
            rightUpperPitch = socialArmWave
            rightElbowFlex = 34f
        } else {
            rightUpperPitch = sin(elapsedRenderSec * 1.4f + phaseSeed) * 2.5f
            rightElbowFlex = 9f
        }

        val leftUpperPitch: Float
        val leftElbowFlex: Float
        if (hasFirearm && (isAiming || isTwoHanded)) {
            leftUpperPitch = if (isAiming) -68f - recoilKick * 8f else -40f - strideSin * 8f * speedBlend
            leftElbowFlex = if (isAiming) 18f else 36f
        } else if (hasFirearm) {
            leftUpperPitch = -22f - strideSin * 20f * speedBlend
            leftElbowFlex = 24f
        } else if (isAirborne) {
            leftUpperPitch = 22f
            leftElbowFlex = 28f
        } else if (isMoving) {
            leftUpperPitch = -strideSin * 28f * speedBlend
            leftElbowFlex = (16f + maxOf(0f, strideSin) * 30f * speedBlend).coerceIn(8f, 52f)
        } else {
            leftUpperPitch = socialArmWave * 0.45f
            leftElbowFlex = 9f
        }

        val leftArmYawIn = if (hasFirearm && (isAiming || isTwoHanded)) 26f else 0f
        val rightArmYawIn = if (hasFirearm) -10f else 0f

        drawArticulatedArm(
            rig = rig,
            rootPos = pos,
            yawDeg = yawDeg + torsoTwistDeg,
            shoulderX = -shoulderX,
            shoulderY = 1.26f + pelvisBob,
            upperPitch = leftUpperPitch,
            elbowFlexDeg = leftElbowFlex,
            localYaw = leftArmYawIn,
            tintR = tintR, tintG = tintG, tintB = tintB
        )
        drawArticulatedArm(
            rig = rig,
            rootPos = pos,
            yawDeg = yawDeg + torsoTwistDeg,
            shoulderX = shoulderX,
            shoulderY = 1.26f + pelvisBob,
            upperPitch = rightUpperPitch,
            elbowFlexDeg = rightElbowFlex,
            localYaw = rightArmYawIn,
            tintR = tintR, tintG = tintG, tintB = tintB,
            weaponMesh = if (hasFirearm && weaponType != null) (weaponMeshes[weaponType] ?: weaponPropMesh) else null,
            recoilKick = recoilKick
        )

        // Articulated Thighs + Anatomical Knees/Shin-Boots (knees flex naturally backward on swing & push-off)
        val leftThighPitch: Float
        val leftKneeFlex: Float
        val rightThighPitch: Float
        val rightKneeFlex: Float
        if (isAirborne) {
            leftThighPitch = -28f
            leftKneeFlex = 42f
            rightThighPitch = 14f
            rightKneeFlex = 24f
        } else if (isMoving) {
            val legAmp = 33f * speedBlend.coerceAtMost(1.35f)
            leftThighPitch = strideSin * legAmp
            rightThighPitch = -strideSin * legAmp
            // Peak knee flex happens during recovery / toe-off swing through rather than locking stiff
            leftKneeFlex = (maxOf(0f, strideSin) * 26f + maxOf(0f, -strideCos) * 44f) * speedBlend.coerceAtMost(1.25f)
            rightKneeFlex = (maxOf(0f, -strideSin) * 26f + maxOf(0f, strideCos) * 44f) * speedBlend.coerceAtMost(1.25f)
        } else {
            leftThighPitch = -2f
            leftKneeFlex = 4f
            rightThighPitch = 2f
            rightKneeFlex = 4f
        }

        drawArticulatedLeg(rig, pos, yawDeg, -hipX, 0.68f + pelvisBob * 0.4f, leftThighPitch, leftKneeFlex)
        drawArticulatedLeg(rig, pos, yawDeg, hipX, 0.68f + pelvisBob * 0.4f, rightThighPitch, rightKneeFlex)
    }

    private fun drawArticulatedArm(
        rig: CharacterRigMeshes,
        rootPos: Vec3,
        yawDeg: Float,
        shoulderX: Float,
        shoulderY: Float,
        upperPitch: Float,
        elbowFlexDeg: Float,
        localYaw: Float,
        tintR: Float, tintG: Float, tintB: Float,
        weaponMesh: GpuMesh? = null,
        recoilKick: Float = 0f
    ) {
        // Upper arm
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, rootPos.x, rootPos.y, rootPos.z)
        Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.translateM(modelMatrix, 0, shoulderX, shoulderY, 0f)
        if (localYaw != 0f) Matrix.rotateM(modelMatrix, 0, localYaw, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, upperPitch, 1f, 0f, 0f)
        submitMesh(rig.upperArm, tintR, tintG, tintB)

        // Elbow -> Forearm + Hand (negative X rotation bends forearm forward +Z)
        Matrix.translateM(modelMatrix, 0, 0f, -0.26f, 0f)
        Matrix.rotateM(modelMatrix, 0, -elbowFlexDeg, 1f, 0f, 0f)
        submitMesh(rig.forearm, tintR, tintG, tintB)

        // Held Weapon at hand palm, keeping barrel leveled horizontally along aim line
        if (weaponMesh != null) {
            Matrix.translateM(modelMatrix, 0, -0.02f, -0.255f, 0.015f)
            Matrix.rotateM(modelMatrix, 0, -(upperPitch - elbowFlexDeg) - recoilKick * 12f, 1f, 0f, 0f)
            submitMesh(weaponMesh, 1f, 1f, 1f)
        }
    }

    private fun drawArticulatedLeg(
        rig: CharacterRigMeshes,
        rootPos: Vec3,
        yawDeg: Float,
        hipX: Float,
        hipY: Float,
        thighPitch: Float,
        kneeFlexDeg: Float
    ) {
        // Thigh
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, rootPos.x, rootPos.y, rootPos.z)
        Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.translateM(modelMatrix, 0, hipX, hipY, 0f)
        Matrix.rotateM(modelMatrix, 0, thighPitch, 1f, 0f, 0f)
        submitMesh(rig.thigh, 1f, 1f, 1f)

        // Knee -> Shin + Boot (positive X rotation flexes knee naturally backward -Z)
        Matrix.translateM(modelMatrix, 0, 0f, -0.33f, 0f)
        Matrix.rotateM(modelMatrix, 0, kneeFlexDeg.coerceIn(0f, 75f), 1f, 0f, 0f)
        submitMesh(rig.shinBoot, 1f, 1f, 1f)
    }

    private fun drawMesh(
        mesh: GpuMesh,
        x: Float, y: Float, z: Float,
        yawDeg: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float = 1f, g: Float = 1f, b: Float = 1f
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        if (yawDeg != 0f) Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        if (sx != 1f || sy != 1f || sz != 1f) Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        submitMesh(mesh, r, g, b)
    }

    private fun submitMesh(mesh: GpuMesh, tintR: Float, tintG: Float, tintB: Float) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        // Extract upper-left 3x3 for normal matrix
        normalMatrix[0] = modelMatrix[0]; normalMatrix[1] = modelMatrix[1]; normalMatrix[2] = modelMatrix[2]
        normalMatrix[3] = modelMatrix[4]; normalMatrix[4] = modelMatrix[5]; normalMatrix[5] = modelMatrix[6]
        normalMatrix[6] = modelMatrix[8]; normalMatrix[7] = modelMatrix[9]; normalMatrix[8] = modelMatrix[10]

        GLES30.glUniformMatrix4fv(uMVP, 1, false, mvpMatrix, 0)
        GLES30.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
        GLES30.glUniformMatrix3fv(uNormal, 1, false, normalMatrix, 0)
        GLES30.glUniform3f(uColorTint, tintR, tintG, tintB)
        mesh.draw()
    }
}
