package com.example.vehicle

import com.example.engine.WorldBuilding
import com.example.engine.WorldMap
import com.example.model.Vec3
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

data class VehicleInput(
    val throttle: Float = 0f,    // 0..1
    val brake: Float = 0f,       // 0..1
    val steer: Float = 0f,       // -1 (left) .. +1 (right)
    val handbrake: Boolean = false,
    val nitro: Boolean = false
)

/**
 * Mobile-optimized 4-wheel weight-transfer & slip-angle vehicle physics controller.
 * Simulates forward/lateral tire friction, speed-sensitive steering, handbrake drifting,
 * suspension pitch/roll, jump ramps, and AABB collision response.
 */
class VehiclePhysicsController(
    val id: String,
    initialPos: Vec3,
    initialYawDeg: Float = 0f,
    var build: VehicleBuild = VehicleBuild(),
    val isPlayerCar: Boolean = true
) {
    var pos: Vec3 = initialPos
    var vel: Vec3 = Vec3()
    var yawDeg: Float = initialYawDeg
    var verticalVel: Float = 0f
    var wheelSpinDeg: Float = 0f
    var steerVisualDeg: Float = 0f

    // Suspension dynamics (for visual chassis pitch & body roll in 3D renderer)
    var chassisPitchDeg: Float = 0f
    var chassisRollDeg: Float = 0f
    var nitroCharge: Float = 1.0f // 0..1
    var isNitroActive: Boolean = false
    var isAirborne: Boolean = false
    var isDrifting: Boolean = false
    var currentAirTime: Float = 0f
    var engineRpm: Float = 0.16f
    var currentGear: Int = 1
    var lastImpactStrength: Float = 0f

    val speedMps: Float get() = vel.lengthXZ()
    val speedKmh: Float get() = speedMps * 3.6f

    fun step(dt: Float, input: VehicleInput, buildings: List<WorldBuilding>): Int {
        val safeDt = dt.coerceIn(0.001f, 0.05f)
        val specs = build.computeSpecs()
        val maxSpeedMps = specs.topSpeedKmh / 3.6f

        val yawRad = Math.toRadians(yawDeg.toDouble()).toFloat()
        val forward = Vec3(sin(yawRad), 0f, cos(yawRad))
        val right = Vec3(cos(yawRad), 0f, -sin(yawRad))

        var forwardSpeed = vel.x * forward.x + vel.z * forward.z
        var lateralSpeed = vel.x * right.x + vel.z * right.z

        val groundY = WorldMap.getRampHeightAt(pos.x, pos.z)
        val grounded = pos.y <= groundY + 0.09f

        // Road vs Offroad surface grip
        val onRoad = WorldMap.isRoadAt(pos.x, pos.z)
        val surfaceTraction = if (onRoad) 1.0f else build.tires.offroadTraction.coerceAtLeast(0.68f)

        var accelApplied = 0f

        if (grounded) {
            if (isAirborne && verticalVel < -4.5f) {
                chassisPitchDeg = -6f // Suspension landing squat
            }
            isAirborne = false

            // Nitro energy management
            val usingNitro = input.nitro && nitroCharge > 0.04f && input.throttle > 0.05f
            isNitroActive = usingNitro
            if (usingNitro) {
                nitroCharge = (nitroCharge - safeDt * 0.28f).coerceAtLeast(0f)
            } else {
                nitroCharge = (nitroCharge + safeDt * (if (isDrifting) 0.16f else 0.06f)).coerceAtMost(1f)
            }

            val nitroMult = if (usingNitro) specs.nitroPower * 1.38f else 1f
            val baseAccel = 19.5f * (specs.accelerationRating + 0.35f) * surfaceTraction * nitroMult

            if (input.throttle > 0.01f) {
                if (forwardSpeed < -1.2f) {
                    // Braking from reverse
                    accelApplied = 34f * input.throttle
                } else {
                    val speedFactor = 1f - (abs(forwardSpeed) / (maxSpeedMps * nitroMult)).coerceIn(0f, 0.94f)
                    accelApplied = baseAccel * input.throttle * (0.48f + 0.52f * speedFactor)
                }
                forwardSpeed += accelApplied * safeDt
            }

            if (input.brake > 0.01f) {
                if (forwardSpeed > 1.2f) {
                    val brakeForce = 36f * (0.75f + build.tuning.brakeBiasFront * 0.45f)
                    accelApplied = -brakeForce * input.brake
                    forwardSpeed = (forwardSpeed + accelApplied * safeDt).coerceAtLeast(0f)
                } else {
                    // Reverse gear
                    forwardSpeed = (forwardSpeed - 12.5f * input.brake * safeDt).coerceAtLeast(-16f)
                }
            }

            // Rolling & aerodynamic drag
            val drag = if (input.throttle < 0.05f && input.brake < 0.05f) 1.65f else 0.32f
            forwardSpeed -= forwardSpeed * drag * safeDt
            if (!onRoad && build.tires != TireModule.OFFROAD_KNOBBY) {
                forwardSpeed -= forwardSpeed * 0.45f * safeDt
            }

            // Speed-sensitive steering curve
            val speedNorm = (abs(forwardSpeed) / 28f).coerceIn(0f, 1f)
            val steerAuthority = if (abs(forwardSpeed) > 0.6f) {
                (0.45f + 0.55f * (1f - speedNorm * 0.38f)) * sign(forwardSpeed)
            } else 0f

            val maxSteerRate = 112f * build.tuning.steeringSensitivity *
                (if (input.handbrake) 1.32f else 1.0f) *
                (0.85f + specs.handlingRating * 0.3f)

            val yawDelta = -input.steer * maxSteerRate * steerAuthority * safeDt
            yawDeg = (yawDeg + yawDelta) % 360f
            steerVisualDeg = steerVisualDeg + (-input.steer * 30f - steerVisualDeg) * (safeDt * 12f).coerceAtMost(1f)

            // Lateral tire grip & handbrake drift physics
            val gripCoefficient = if (input.handbrake) {
                2.1f / (build.tires.driftSlipFactor * (0.8f + build.tuning.driftAssist * 0.4f))
            } else {
                8.8f * specs.handlingRating * surfaceTraction
            }
            lateralSpeed -= lateralSpeed * (gripCoefficient * safeDt).coerceAtMost(0.95f)

            // Drift detection
            isDrifting = abs(lateralSpeed) > 3.8f && abs(forwardSpeed) > 7.5f

            // Suspension pitch & lateral roll
            val targetPitch = (-accelApplied * 0.16f) / build.tuning.suspensionStiffness
            val targetRoll = (-lateralSpeed * 0.65f) / (build.suspension.rollStiffness * build.tuning.suspensionStiffness)
            chassisPitchDeg += (targetPitch.coerceIn(-7f, 7f) - chassisPitchDeg) * (safeDt * 9f).coerceAtMost(1f)
            chassisRollDeg += (targetRoll.coerceIn(-9f, 9f) - chassisRollDeg) * (safeDt * 9f).coerceAtMost(1f)
        } else {
            isAirborne = true
            isDrifting = false
            currentAirTime += safeDt
            chassisPitchDeg += ((-verticalVel * 1.1f).coerceIn(-14f, 14f) - chassisPitchDeg) * (safeDt * 5f).coerceAtMost(1f)
        }

        // Reconstruct world velocity
        val newYawRad = Math.toRadians(yawDeg.toDouble()).toFloat()
        val f2 = Vec3(sin(newYawRad), 0f, cos(newYawRad))
        val r2 = Vec3(cos(newYawRad), 0f, -sin(newYawRad))
        vel = Vec3(
            f2.x * forwardSpeed + r2.x * lateralSpeed,
            0f,
            f2.z * forwardSpeed + r2.z * lateralSpeed
        )

        // Vertical ramp launch & gravity
        val prevGroundY = groundY
        val nextX = (pos.x + vel.x * safeDt).coerceIn(-WorldMap.WORLD_HALF_SIZE, WorldMap.WORLD_HALF_SIZE)
        val nextZ = (pos.z + vel.z * safeDt).coerceIn(-WorldMap.WORLD_HALF_SIZE, WorldMap.WORLD_HALF_SIZE)
        val nextGroundY = WorldMap.getRampHeightAt(nextX, nextZ)

        if (grounded && nextGroundY > prevGroundY + 0.02f && forwardSpeed > 4f) {
            // Driving up a ramp gives upward launch momentum
            val slopeVel = (nextGroundY - prevGroundY) / safeDt
            verticalVel = maxOf(verticalVel, slopeVel.coerceAtMost(13.5f))
        }

        verticalVel -= 22f * safeDt
        var nextY = pos.y + verticalVel * safeDt

        var stuntScoreEarned = 0
        if (nextY <= nextGroundY) {
            if (isAirborne && currentAirTime > 0.55f) {
                stuntScoreEarned = (currentAirTime * 180f + abs(forwardSpeed) * 5f).toInt()
            }
            nextY = nextGroundY
            if (verticalVel < 0f) verticalVel = 0f
            currentAirTime = 0f
        }

        pos = Vec3(nextX, nextY, nextZ)
        wheelSpinDeg = (wheelSpinDeg + forwardSpeed * 155f * safeDt) % 360f

        // Compute multi-gear RPM curve for authentic engine audio & tachometer
        val speedNormGear = (abs(forwardSpeed) / maxSpeedMps.coerceAtLeast(15f)).coerceIn(0f, 1.15f)
        currentGear = (1 + (speedNormGear * 5.2f).toInt()).coerceIn(1, 6)
        val gearSlice = 1f / 6f
        val inGearFrac = ((speedNormGear - (currentGear - 1) * gearSlice) / gearSlice).coerceIn(0f, 1f)
        val targetRpm = (0.16f + inGearFrac * 0.72f + input.throttle * 0.14f + (if (isDrifting) 0.18f else 0f)).coerceIn(0.15f, 1.0f)
        engineRpm += (targetRpm - engineRpm) * (safeDt * 12f).coerceAtMost(1f)

        // Building AABB collisions
        lastImpactStrength = 0f
        resolveBuildingCollisions(buildings)

        return stuntScoreEarned
    }

    fun resolveVehicleCollisions(others: List<VehiclePhysicsController>): Float {
        var maxImpact = 0f
        val minSep = 3.35f
        for (other in others) {
            if (other === this) continue
            val dx = pos.x - other.pos.x
            val dz = pos.z - other.pos.z
            val distSq = dx * dx + dz * dz
            if (distSq in 0.0001f..(minSep * minSep)) {
                val dist = sqrt(distSq)
                val nx = dx / dist
                val nz = dz / dist
                val overlap = (minSep - dist) * 0.5f
                pos = pos.copy(x = pos.x + nx * overlap, z = pos.z + nz * overlap)
                other.pos = other.pos.copy(x = other.pos.x - nx * overlap, z = other.pos.z - nz * overlap)

                val relVx = vel.x - other.vel.x
                val relVz = vel.z - other.vel.z
                val closing = relVx * nx + relVz * nz
                if (closing < 0f) {
                    val j = -0.68f * closing
                    vel = vel.copy(x = vel.x + nx * j, z = vel.z + nz * j)
                    other.vel = other.vel.copy(x = other.vel.x - nx * j, z = other.vel.z - nz * j)
                    val impactNorm = (abs(closing) / 18f).coerceIn(0f, 1f)
                    if (impactNorm > maxImpact) maxImpact = impactNorm
                    if (impactNorm > 0.25f) {
                        chassisPitchDeg = 4.5f
                        other.chassisPitchDeg = -4.5f
                    }
                }
            }
        }
        if (maxImpact > lastImpactStrength) lastImpactStrength = maxImpact
        return maxImpact
    }

    private fun resolveBuildingCollisions(buildings: List<WorldBuilding>) {
        val carRadius = 1.65f
        for (b in buildings) {
            if (pos.y > b.pos.y + b.halfExtents.y * 2f) continue
            val minX = b.pos.x - b.halfExtents.x - carRadius
            val maxX = b.pos.x + b.halfExtents.x + carRadius
            val minZ = b.pos.z - b.halfExtents.z - carRadius
            val maxZ = b.pos.z + b.halfExtents.z + carRadius

            if (pos.x in minX..maxX && pos.z in minZ..maxZ) {
                val dxLeft = abs(pos.x - minX)
                val dxRight = abs(maxX - pos.x)
                val dzBack = abs(pos.z - minZ)
                val dzFront = abs(maxZ - pos.z)
                val minPen = minOf(dxLeft, dxRight, dzBack, dzFront)
                when (minPen) {
                    dxLeft -> { pos = pos.copy(x = minX); vel = vel.copy(x = -abs(vel.x) * 0.35f) }
                    dxRight -> { pos = pos.copy(x = maxX); vel = vel.copy(x = abs(vel.x) * 0.35f) }
                    dzBack -> { pos = pos.copy(z = minZ); vel = vel.copy(z = -abs(vel.z) * 0.35f) }
                    else -> { pos = pos.copy(z = maxZ); vel = vel.copy(z = abs(vel.z) * 0.35f) }
                }
                val impact = sqrt(vel.x * vel.x + vel.z * vel.z)
                if (impact > 4.5f) {
                    chassisPitchDeg = 5f
                    val strength = (impact / 20f).coerceIn(0.2f, 1f)
                    if (strength > lastImpactStrength) lastImpactStrength = strength
                }
            }
        }
    }
}
