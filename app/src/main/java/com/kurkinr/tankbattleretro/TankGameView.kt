package com.kurkinr.tankbattleretro

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.media.AudioManager
import android.media.ToneGenerator
import android.view.MotionEvent
import android.view.View
import kotlin.math.min
import kotlin.random.Random

/**
 * Canvas-based gameplay prototype with independent local co-op touch controls.
 * Hold a direction to keep moving and hold fire to shoot repeatedly.
 */
class TankGameView(context: Context) : View(context) {
    private enum class Screen { MENU, MODE, LEVELS, GAME }
    private enum class Direction { UP, RIGHT, DOWN, LEFT }
    private enum class GameMode { SOLO, COOP }
    private enum class PowerUpType { SPEED, POWER_SHOT, SHIELD, EXTRA_LIFE, BOMB }

    private enum class EnemyType(
        val health: Int,
        val moveIntervalMs: Long,
        val fireChance: Int,
        val scoreValue: Int,
        val color: Int
    ) {
        BASIC(1, 720L, 42, 100, Color.rgb(190, 115, 65)),
        ARMORED(3, 980L, 52, 250, Color.rgb(105, 155, 190)),
        FAST(1, 390L, 62, 150, Color.rgb(225, 185, 65))
    }

    private data class Tank(
        var x: Int,
        var y: Int,
        var direction: Direction,
        var alive: Boolean = true,
        val player: Boolean = false,
        val type: EnemyType = EnemyType.BASIC,
        var health: Int = type.health,
        var lastMoveAt: Long = 0L,
        var speedUntil: Long = 0L,
        var rapidFireUntil: Long = 0L,
        var shieldUntil: Long = 0L
    )

    private data class Bullet(
        var x: Int,
        var y: Int,
        val direction: Direction,
        val fromPlayer: Boolean,
        val damage: Int = 1
    )

    private data class HeldControl(
        val player: Int,
        val direction: Direction? = null,
        val firing: Boolean = false
    )

    private data class PowerUp(val x: Int, val y: Int, val type: PowerUpType)

    private data class Explosion(
        val x: Int,
        val y: Int,
        val startedAt: Long,
        val durationMs: Long = 420L,
        val large: Boolean = true
    )

    private var screen = Screen.MENU
    private var mode = GameMode.SOLO
    private var selectedLevel = 1
    private var score = 0
    private val preferences by lazy { context.getSharedPreferences("tank_battle_retro", Context.MODE_PRIVATE) }
    private var bestScore = preferences.getInt("best_score", 0)
    private var bestWave = preferences.getInt("best_wave", 1)
    private var resultSaved = false
    private var soundEnabled = preferences.getBoolean("sound_enabled", true)
    private var toneGenerator: ToneGenerator? = null
    private var player1Lives = 3
    private var player2Lives = 3
    private var player2: Tank? = null
    private var wave = 1
    private var gameOver = false

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val buttonRects = mutableListOf<Pair<RectF, () -> Unit>>()
    private val heldControls = mutableMapOf<Int, HeldControl>()
    private var lastHeldMove1 = 0L
    private var lastHeldMove2 = 0L
    private var scale = 1f
    private var offsetX = 0f
    private var offsetY = 0f

    private val designWidth = 960f
    private val designHeight = 540f
    private val gridSize = 13
    private val tile = 30f
    private val boardX = 285f
    private val boardY = 80f
    private val map = Array(gridSize) { IntArray(gridSize) }
    private val bullets = mutableListOf<Bullet>()
    private val explosions = mutableListOf<Explosion>()
    private val powerUps = mutableListOf<PowerUp>()
    private val enemies = mutableListOf<Tank>()
    private lateinit var player: Tank
    private var lastEnemyMove = 0L
    private var lastBulletMove = 0L
    private var lastShot = 0L
    private var lastShot2 = 0L
    private var lastFrame = 0L

    init {
        isFocusable = true
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        scale = min(width / designWidth, height / designHeight).coerceAtLeast(0.1f)
        offsetX = (width - designWidth * scale) / 2f
        offsetY = (height - designHeight * scale) / 2f

        canvas.save()
        canvas.translate(offsetX, offsetY)
        canvas.scale(scale, scale)
        buttonRects.clear()
        drawBackground(canvas)

        when (screen) {
            Screen.MENU -> drawMenu(canvas)
            Screen.MODE -> drawModeSelection(canvas)
            Screen.LEVELS -> drawLevelSelection(canvas)
            Screen.GAME -> {
                updateGame()
                drawGame(canvas)
                postInvalidateOnAnimation()
            }
        }
        canvas.restore()
    }

    private fun drawBackground(canvas: Canvas) {
        canvas.drawColor(Color.rgb(12, 18, 15))
        paint.color = Color.rgb(25, 39, 30)
        paint.strokeWidth = 1f
        for (x in 0..designWidth.toInt() step 48) {
            canvas.drawLine(x.toFloat(), 0f, x.toFloat(), designHeight, paint)
        }
        for (y in 0..designHeight.toInt() step 48) {
            canvas.drawLine(0f, y.toFloat(), designWidth, y.toFloat(), paint)
        }
        paint.color = Color.rgb(110, 145, 92)
        paint.textSize = 16f
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText("TANK BATTLE RETRO", designWidth / 2f, 42f, paint)
    }

    private fun drawMenu(canvas: Canvas) {
        drawTitle(canvas, "TANK BATTLE", "RETRO")
        paint.color = Color.rgb(185, 195, 155)
        paint.textSize = 18f
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText("BEST SCORE: $bestScore    BEST WAVE: $bestWave", designWidth / 2f, 190f, paint)
        addButton(canvas, "PLAY", 350f, 235f, 260f, 58f) { screen = Screen.MODE }
        addButton(canvas, "LEVELS", 350f, 310f, 260f, 52f) {
            mode = GameMode.SOLO
            screen = Screen.LEVELS
        }
        addButton(canvas, if (soundEnabled) "SOUND: ON" else "SOUND: OFF", 350f, 380f, 260f, 48f) {
            soundEnabled = !soundEnabled
            preferences.edit().putBoolean("sound_enabled", soundEnabled).apply()
            if (!soundEnabled) toneGenerator?.stopTone()
        }
        drawTank(canvas, 205f, 300f, Direction.UP, Color.rgb(92, 170, 72))
        drawTank(canvas, 755f, 300f, Direction.DOWN, Color.rgb(180, 145, 70))
    }

    private fun drawModeSelection(canvas: Canvas) {
        drawTitle(canvas, "SELECT MODE", "ONE DEVICE - TWO PLAYERS SUPPORTED")
        addButton(canvas, "SINGLE PLAYER", 300f, 220f, 360f, 62f) {
            mode = GameMode.SOLO
            screen = Screen.LEVELS
        }
        addButton(canvas, "LOCAL CO-OP", 300f, 300f, 360f, 62f) {
            mode = GameMode.COOP
            screen = Screen.LEVELS
        }
        addButton(canvas, "BACK", 30f, 465f, 150f, 44f) { screen = Screen.MENU }
    }

    private fun drawLevelSelection(canvas: Canvas) {
        drawTitle(canvas, "SELECT LEVEL", "MODE: " + if (mode == GameMode.SOLO) "SINGLE PLAYER" else "LOCAL CO-OP")
        for (level in 1..6) {
            val col = (level - 1) % 3
            val row = (level - 1) / 3
            val x = 245f + col * 165f
            val y = 190f + row * 90f
            addButton(canvas, "LEVEL $level", x, y, 145f, 62f) {
                selectedLevel = level
                startGame()
            }
        }
        addButton(canvas, "BACK", 30f, 465f, 150f, 44f) { screen = if (mode == GameMode.SOLO) Screen.MENU else Screen.MODE }
    }

    private fun startGame() {
        score = 0
        resultSaved = false
        player1Lives = 3
        player2Lives = if (mode == GameMode.COOP) 3 else 0
        player2 = if (mode == GameMode.COOP) Tank(8, 11, Direction.UP, player = true) else null
        wave = 1
        gameOver = false
        bullets.clear()
        explosions.clear()
        powerUps.clear()
        enemies.clear()
        buildMap(selectedLevel)
        player = Tank(6, 11, Direction.UP, player = true)
        spawnWave()
        playTone(ToneGenerator.TONE_PROP_ACK, 120)
        lastEnemyMove = System.currentTimeMillis()
        lastBulletMove = lastEnemyMove
        lastShot = 0L
        lastShot2 = 0L
        lastHeldMove1 = 0L
        lastHeldMove2 = 0L
        heldControls.clear()
        lastFrame = lastEnemyMove
        screen = Screen.GAME
    }

    // Tile codes: 0 empty, 1 destructible brick, 2 steel, 3 base, 4 water, 5 forest.
    private fun buildMap(level: Int) {
        for (y in 0 until gridSize) map[y].fill(0)
        for (x in 0 until gridSize) {
            map[0][x] = 1
            map[gridSize - 1][x] = 1
        }
        for (y in 0 until gridSize) {
            map[y][0] = 1
            map[y][gridSize - 1] = 1
        }

        // Each level has its own layout. Terrain is encoded as x, y, tile code.
        val layouts = listOf(
            arrayOf(intArrayOf(2,3,1), intArrayOf(3,3,1), intArrayOf(9,3,1), intArrayOf(2,7,2), intArrayOf(10,7,2), intArrayOf(5,5,1), intArrayOf(7,5,1), intArrayOf(4,7,5), intArrayOf(8,7,5)),
            arrayOf(intArrayOf(2,4,4), intArrayOf(3,4,4), intArrayOf(9,4,4), intArrayOf(10,4,4), intArrayOf(4,3,1), intArrayOf(8,3,1), intArrayOf(4,7,1), intArrayOf(8,7,1), intArrayOf(5,6,5), intArrayOf(7,6,5)),
            arrayOf(intArrayOf(2,3,5), intArrayOf(3,3,5), intArrayOf(9,3,5), intArrayOf(10,3,5), intArrayOf(4,5,1), intArrayOf(5,5,1), intArrayOf(7,5,1), intArrayOf(8,5,1), intArrayOf(4,7,2), intArrayOf(8,7,2)),
            arrayOf(intArrayOf(3,3,2), intArrayOf(4,3,2), intArrayOf(8,3,2), intArrayOf(9,3,2), intArrayOf(2,6,4), intArrayOf(3,6,4), intArrayOf(9,6,4), intArrayOf(10,6,4), intArrayOf(5,7,5), intArrayOf(7,7,5)),
            arrayOf(intArrayOf(2,3,1), intArrayOf(3,3,1), intArrayOf(9,3,1), intArrayOf(10,3,1), intArrayOf(2,6,5), intArrayOf(3,6,5), intArrayOf(9,6,5), intArrayOf(10,6,5), intArrayOf(5,5,4), intArrayOf(6,5,4), intArrayOf(7,5,4)),
            arrayOf(intArrayOf(2,4,2), intArrayOf(3,4,1), intArrayOf(9,4,1), intArrayOf(10,4,2), intArrayOf(4,3,5), intArrayOf(5,3,5), intArrayOf(7,3,5), intArrayOf(8,3,5), intArrayOf(4,7,4), intArrayOf(5,7,4), intArrayOf(7,7,4), intArrayOf(8,7,4))
        )
        layouts[(level - 1).coerceIn(0, layouts.lastIndex)].forEach { cell ->
            map[cell[1]][cell[0]] = cell[2]
        }

        // Keep spawn lanes and the base approach open on every map.
        for (y in 1..2) {
            map[y][2] = 0
            map[y][6] = 0
            map[y][10] = 0
        }
        for (y in 9..11) map[y][6] = 0
        map[12][6] = 3
        map[11][5] = 1
        map[11][7] = 1
    }

    private fun spawnWave() {
        enemies.clear()
        val count = (2 + wave).coerceAtMost(5)
        val spawnPoints = listOf(2 to 1, 6 to 1, 10 to 1, 3 to 2, 9 to 2)
        repeat(count) { index ->
            val point = spawnPoints[index]
            val type = when {
                wave >= 3 && index % 3 == 2 -> EnemyType.FAST
                wave >= 2 && index % 3 == 1 -> EnemyType.ARMORED
                else -> EnemyType.BASIC
            }
            enemies += Tank(point.first, point.second, Direction.DOWN, type = type)
        }
    }

    private fun updateGame() {
        if (gameOver || !::player.isInitialized) return
        val now = System.currentTimeMillis()
        explosions.removeAll { now - it.startedAt >= it.durationMs }
        processHeldControls(now)
        if (now - lastBulletMove >= 180L) {
            moveBullets()
            lastBulletMove = now
        }
        if (now - lastEnemyMove >= 100L) {
            moveEnemies(now)
            lastEnemyMove = now
        }
        if (!player.alive && player1Lives > 0) {
            player1Lives--
            if (player1Lives > 0) player = Tank(6, 11, Direction.UP, player = true)
        }
        val second = player2
        if (second != null && !second.alive && player2Lives > 0) {
            player2Lives--
            if (player2Lives > 0) player2 = Tank(8, 11, Direction.UP, player = true)
        }
        if (!player.alive && (player2 == null || !player2!!.alive)) gameOver = true
        if (enemies.none { it.alive }) {
            wave++
            spawnWave()
        }
        if (gameOver) saveResult()
        lastFrame = now
    }

    private fun saveResult() {
        if (resultSaved) return
        resultSaved = true
        val newBestScore = maxOf(bestScore, score)
        val newBestWave = maxOf(bestWave, wave)
        if (newBestScore != bestScore || newBestWave != bestWave) {
            bestScore = newBestScore
            bestWave = newBestWave
            preferences.edit()
                .putInt("best_score", bestScore)
                .putInt("best_wave", bestWave)
                .apply()
        }
    }

    private fun addExplosion(x: Int, y: Int, large: Boolean = true) {
        explosions += Explosion(x, y, System.currentTimeMillis(), if (large) 460L else 260L, large)
    }

    private fun spawnPowerUp() {
        if (powerUps.size >= 2) return
        val candidates = mutableListOf<Pair<Int, Int>>()
        for (y in 2 until gridSize - 1) for (x in 1 until gridSize - 1) {
            if (map[y][x] == 0 &&
                (player.x != x || player.y != y) &&
                (player2 == null || player2?.let { it.x != x || it.y != y } == true) &&
                enemies.none { it.alive && it.x == x && it.y == y } &&
                powerUps.none { it.x == x && it.y == y }
            ) candidates += x to y
        }
        if (candidates.isNotEmpty()) {
            val cell = candidates.random()
            powerUps += PowerUp(cell.first, cell.second, PowerUpType.values().random())
        }
    }

    private fun collectPowerUp(tank: Tank) {
        val item = powerUps.firstOrNull { it.x == tank.x && it.y == tank.y } ?: return
        powerUps.remove(item)
        val now = System.currentTimeMillis()
        when (item.type) {
            PowerUpType.SPEED -> tank.speedUntil = now + 8_000L
            PowerUpType.POWER_SHOT -> tank.rapidFireUntil = now + 8_000L
            PowerUpType.SHIELD -> tank.shieldUntil = now + 8_000L
            PowerUpType.EXTRA_LIFE -> {
                if (tank === player) player1Lives = (player1Lives + 1).coerceAtMost(9)
                else player2Lives = (player2Lives + 1).coerceAtMost(9)
            }
            PowerUpType.BOMB -> {
                enemies.filter { it.alive }.forEach { enemy ->
                    enemy.alive = false
                    addExplosion(enemy.x, enemy.y, large = true)
                    score += enemy.type.scoreValue
                }
                playTone(ToneGenerator.TONE_PROP_ACK, 220)
            }
        }
        if (item.type != PowerUpType.BOMB) playTone(ToneGenerator.TONE_PROP_ACK, 140)
        invalidate()
    }

    private fun drawPowerUps(canvas: Canvas) {
        powerUps.forEach { item ->
            val cx = boardX + item.x * tile + tile / 2f
            val cy = boardY + item.y * tile + tile / 2f
            val color = when (item.type) {
                PowerUpType.SPEED -> Color.rgb(80, 220, 120)
                PowerUpType.POWER_SHOT -> Color.rgb(255, 155, 55)
                PowerUpType.SHIELD -> Color.rgb(80, 205, 255)
                PowerUpType.EXTRA_LIFE -> Color.rgb(245, 90, 135)
                PowerUpType.BOMB -> Color.rgb(225, 225, 90)
            }
            paint.color = Color.argb(220, 15, 20, 15)
            canvas.drawCircle(cx, cy, 12f, paint)
            paint.color = color
            canvas.drawCircle(cx, cy, 9f, paint)
            paint.color = Color.BLACK
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = 13f
            paint.typeface = android.graphics.Typeface.DEFAULT_BOLD
            val glyph = when (item.type) {
                PowerUpType.SPEED -> "S"
                PowerUpType.POWER_SHOT -> "P"
                PowerUpType.SHIELD -> "D"
                PowerUpType.EXTRA_LIFE -> "+"
                PowerUpType.BOMB -> "B"
            }
            canvas.drawText(glyph, cx, cy + 5f, paint)
        }
    }

    private fun playTone(tone: Int, durationMs: Int = 90) {
        if (!soundEnabled) return
        try {
            val generator = toneGenerator ?: ToneGenerator(AudioManager.STREAM_MUSIC, 45).also {
                toneGenerator = it
            }
            generator.startTone(tone, durationMs)
        } catch (_: RuntimeException) {
            // Audio is optional: gameplay must continue if the device cannot play tones.
        }
    }

    override fun onDetachedFromWindow() {
        toneGenerator?.release()
        toneGenerator = null
        super.onDetachedFromWindow()
    }

    private fun moveEnemies(now: Long) {
        val directions = Direction.values()
        enemies.filter { it.alive }.forEach { enemy ->
            if (now - enemy.lastMoveAt < enemy.type.moveIntervalMs) return@forEach
            enemy.lastMoveAt = now
            val targets = listOfNotNull(player.takeIf { it.alive }, player2?.takeIf { it.alive })
            val target = targets.minByOrNull { kotlin.math.abs(it.x - enemy.x) + kotlin.math.abs(it.y - enemy.y) } ?: player
            val targetDirection = when {
                Random.nextBoolean() -> if (target.x < enemy.x) Direction.LEFT else Direction.RIGHT
                else -> if (target.y > enemy.y) Direction.DOWN else Direction.UP
            }
            enemy.direction = targetDirection
            val (dx, dy) = delta(targetDirection)
            val nx = enemy.x + dx
            val ny = enemy.y + dy
            if (canTankEnter(nx, ny, enemy)) {
                enemy.x = nx
                enemy.y = ny
            } else {
                enemy.direction = directions.random()
            }
            if (Random.nextInt(100) < enemy.type.fireChance) fire(enemy, false)
        }
    }

    private fun moveBullets() {
        val iterator = bullets.iterator()
        while (iterator.hasNext()) {
            val bullet = iterator.next()
            val (dx, dy) = delta(bullet.direction)
            bullet.x += dx
            bullet.y += dy
            if (bullet.x !in 0 until gridSize || bullet.y !in 0 until gridSize) {
                iterator.remove()
                continue
            }
            val tileCode = map[bullet.y][bullet.x]
            if (tileCode == 1) {
                addExplosion(bullet.x, bullet.y, large = false)
                playTone(ToneGenerator.TONE_PROP_BEEP, 55)
                map[bullet.y][bullet.x] = 0
                if (bullet.fromPlayer) score += 10
                iterator.remove()
                continue
            }
            if (tileCode == 2 || tileCode == 4) {
                addExplosion(bullet.x, bullet.y, large = false)
                playTone(ToneGenerator.TONE_PROP_NACK, 45)
                iterator.remove()
                continue
            }
            if (tileCode == 3) {
                iterator.remove()
                if (!bullet.fromPlayer) {
                    addExplosion(bullet.x, bullet.y, large = true)
                    gameOver = true
                    playTone(ToneGenerator.TONE_PROP_NACK, 320)
                }
                continue
            }
            if (bullet.fromPlayer) {
                val hit = enemies.firstOrNull { it.alive && it.x == bullet.x && it.y == bullet.y }
                if (hit != null) {
                    hit.health -= bullet.damage
                    if (hit.health <= 0) {
                        addExplosion(hit.x, hit.y, large = true)
                        hit.alive = false
                        playTone(ToneGenerator.TONE_PROP_ACK, 110)
                        score += hit.type.scoreValue
                        if (Random.nextInt(100) < 35) spawnPowerUp()
                    } else {
                        addExplosion(hit.x, hit.y, large = false)
                        playTone(ToneGenerator.TONE_PROP_NACK, 65)
                    }
                    iterator.remove()
                }
            } else {
                val hitPlayer = listOfNotNull(player, player2).firstOrNull {
                    it.alive && it.x == bullet.x && it.y == bullet.y
                }
                if (hitPlayer != null) {
                    addExplosion(hitPlayer.x, hitPlayer.y, large = true)
                    playTone(ToneGenerator.TONE_PROP_NACK, 150)
                    if (System.currentTimeMillis() < hitPlayer.shieldUntil) {
                        addExplosion(hitPlayer.x, hitPlayer.y, large = false)
                        playTone(ToneGenerator.TONE_PROP_NACK, 55)
                    } else {
                        hitPlayer.alive = false
                    }
                    iterator.remove()
                }
            }
        }
    }

    private fun fire(tank: Tank, fromPlayer: Boolean) {
        val now = System.currentTimeMillis()
        val cooldown = if (fromPlayer && now < tank.rapidFireUntil) 160L else 350L
        if (fromPlayer && now - (if (tank === player) lastShot else lastShot2) < cooldown) return
        if (fromPlayer) {
            if (tank === player) lastShot = now else lastShot2 = now
        }
        val poweredShot = fromPlayer && now < tank.rapidFireUntil
        bullets += Bullet(tank.x, tank.y, tank.direction, fromPlayer, if (poweredShot) 2 else 1)
        playTone(if (fromPlayer) ToneGenerator.TONE_PROP_BEEP2 else ToneGenerator.TONE_PROP_BEEP, 65)
    }

    private fun canTankEnter(x: Int, y: Int, moving: Tank): Boolean {
        if (x !in 1 until gridSize - 1 || y !in 1 until gridSize - 1) return false
        if (map[y][x] != 0 && map[y][x] != 5) return false
        if (moving !== player && player.alive && player.x == x && player.y == y) return false
        val second = player2
        if (moving !== second && second != null && second.alive && second.x == x && second.y == y) return false
        return enemies.none { it !== moving && it.alive && it.x == x && it.y == y }
    }

    private fun processHeldControls(now: Long) {
        heldControls.values.forEach { control ->
            val tank = if (control.player == 1) player else player2
            if (control.firing) {
                if (tank != null) fire(tank, true)
            } else {
                val lastMove = if (control.player == 1) lastHeldMove1 else lastHeldMove2
                val moveInterval = if (tank != null && now < tank.speedUntil) 85L else 165L
                if (now - lastMove >= moveInterval) {
                    control.direction?.let { movePlayer(tank, it) }
                    if (control.player == 1) lastHeldMove1 = now else lastHeldMove2 = now
                }
            }
        }
    }

    private fun heldControlAt(x: Float, y: Float): HeldControl? {
        fun inside(left: Float, top: Float, width: Float, height: Float) =
            x >= left && x <= left + width && y >= top && y <= top + height

        fun dpad(player: Int, left: Float): HeldControl? = when {
            inside(left + 48f, 218f, 48f, 42f) -> HeldControl(player, Direction.UP)
            inside(left, 264f, 48f, 42f) -> HeldControl(player, Direction.LEFT)
            inside(left + 48f, 310f, 48f, 42f) -> HeldControl(player, Direction.DOWN)
            inside(left + 96f, 264f, 48f, 42f) -> HeldControl(player, Direction.RIGHT)
            else -> null
        }

        if (mode == GameMode.COOP && inside(770f, 405f, 145f, 48f)) return HeldControl(2, firing = true)
        if (mode == GameMode.SOLO && inside(770f, 270f, 150f, 72f)) return HeldControl(1, firing = true)
        if (mode == GameMode.COOP && inside(45f, 405f, 145f, 48f)) return HeldControl(1, firing = true)
        return dpad(1, 35f) ?: if (mode == GameMode.COOP) dpad(2, 755f) else null
    }

    private fun movePlayer(tank: Tank?, direction: Direction) {
        if (gameOver || tank == null || !tank.alive) return
        tank.direction = direction
        val (dx, dy) = delta(direction)
        val nx = tank.x + dx
        val ny = tank.y + dy
        if (canTankEnter(nx, ny, tank)) {
            tank.x = nx
            tank.y = ny
            collectPowerUp(tank)
        }
        invalidate()
    }

    private fun delta(direction: Direction): Pair<Int, Int> = when (direction) {
        Direction.UP -> 0 to -1
        Direction.RIGHT -> 1 to 0
        Direction.DOWN -> 0 to 1
        Direction.LEFT -> -1 to 0
    }

    private fun drawGame(canvas: Canvas) {
        val lifeLabel = if (mode == GameMode.SOLO) "LIVES $player1Lives" else "P1 $player1Lives   P2 $player2Lives"
        drawTitle(canvas, "LEVEL $selectedLevel", "SCORE $score     $lifeLabel     WAVE $wave")
        drawBoard(canvas)
        drawPowerUps(canvas)
        if (player.alive) drawTankCell(canvas, player, Color.rgb(100, 190, 75))
        player2?.takeIf { it.alive }?.let { drawTankCell(canvas, it, Color.rgb(70, 175, 210)) }
        enemies.filter { it.alive }.forEach { drawTankCell(canvas, it, it.type.color) }
        bullets.forEach { bullet ->
            paint.color = if (bullet.fromPlayer) Color.YELLOW else Color.rgb(255, 120, 80)
            val cx = boardX + bullet.x * tile + tile / 2f
            val cy = boardY + bullet.y * tile + tile / 2f
            canvas.drawCircle(cx, cy, 4f, paint)
        }
        drawExplosions(canvas, System.currentTimeMillis())
        drawControls(canvas)
        addButton(canvas, "MENU", 20f, 20f, 100f, 42f) { screen = Screen.MENU }
        if (gameOver) {
            paint.color = Color.argb(210, 0, 0, 0)
            canvas.drawRect(0f, 0f, designWidth, designHeight, paint)
            drawTitle(canvas, "MISSION FAILED", "FINAL SCORE: $score    BEST: $bestScore    WAVE RECORD: $bestWave")
            addButton(canvas, "TRY AGAIN", 350f, 260f, 260f, 56f) { startGame() }
            addButton(canvas, "MAIN MENU", 350f, 330f, 260f, 50f) { screen = Screen.MENU }
        }
    }

    private fun drawExplosions(canvas: Canvas, now: Long) {
        explosions.forEach { explosion ->
            val progress = ((now - explosion.startedAt).toFloat() / explosion.durationMs).coerceIn(0f, 1f)
            val cx = boardX + explosion.x * tile + tile / 2f
            val cy = boardY + explosion.y * tile + tile / 2f
            val maxRadius = if (explosion.large) 19f else 10f
            val radius = maxRadius * (0.35f + progress * 0.65f)
            val alpha = ((1f - progress) * 235f).toInt().coerceIn(0, 235)

            paint.style = Paint.Style.FILL
            paint.color = Color.argb(alpha, 255, 120, 25)
            canvas.drawCircle(cx, cy, radius, paint)
            paint.color = Color.argb(alpha, 255, 220, 95)
            canvas.drawCircle(cx, cy, radius * 0.52f, paint)

            paint.style = Paint.Style.STROKE
            paint.strokeWidth = if (explosion.large) 2.5f else 1.5f
            paint.color = Color.argb(alpha, 255, 235, 150)
            canvas.drawCircle(cx, cy, radius * 1.18f, paint)
            paint.style = Paint.Style.FILL
            val particleOffset = radius * 1.35f
            val particleRadius = if (explosion.large) 2.5f else 1.5f
            paint.color = Color.argb(alpha, 255, 170, 55)
            canvas.drawCircle(cx - particleOffset, cy, particleRadius, paint)
            canvas.drawCircle(cx + particleOffset, cy, particleRadius, paint)
            canvas.drawCircle(cx, cy - particleOffset, particleRadius, paint)
            canvas.drawCircle(cx, cy + particleOffset, particleRadius, paint)
        }
        paint.style = Paint.Style.FILL
    }

    private fun drawBoard(canvas: Canvas) {
        paint.color = Color.rgb(35, 48, 36)
        canvas.drawRect(boardX - 4f, boardY - 4f, boardX + gridSize * tile + 4f, boardY + gridSize * tile + 4f, paint)
        for (y in 0 until gridSize) {
            for (x in 0 until gridSize) {
                val left = boardX + x * tile
                val top = boardY + y * tile
                paint.color = if ((x + y) % 2 == 0) Color.rgb(47, 65, 47) else Color.rgb(42, 58, 43)
                canvas.drawRect(left, top, left + tile, top + tile, paint)
                when (map[y][x]) {
                    1 -> {
                        paint.color = Color.rgb(150, 82, 48)
                        canvas.drawRect(left + 2f, top + 2f, left + tile - 2f, top + tile - 2f, paint)
                        paint.color = Color.rgb(190, 120, 75)
                        canvas.drawLine(left + 2f, top + tile / 2f, left + tile - 2f, top + tile / 2f, paint)
                        canvas.drawLine(left + tile / 2f, top + 2f, left + tile / 2f, top + tile / 2f, paint)
                    }
                    2 -> {
                        paint.color = Color.rgb(115, 125, 130)
                        canvas.drawRect(left + 2f, top + 2f, left + tile - 2f, top + tile - 2f, paint)
                        paint.color = Color.rgb(165, 175, 180)
                        canvas.drawLine(left + 4f, top + 5f, left + tile - 5f, top + 5f, paint)
                    }
                    3 -> {
                        paint.color = Color.rgb(220, 190, 70)
                        canvas.drawRect(left + 3f, top + 3f, left + tile - 3f, top + tile - 3f, paint)
                        paint.color = Color.BLACK
                        canvas.drawText("★", left + tile / 2f, top + 21f, paint)
                    }
                    4 -> {
                        paint.color = Color.rgb(35, 105, 165)
                        canvas.drawRect(left + 1f, top + 1f, left + tile - 1f, top + tile - 1f, paint)
                        paint.color = Color.rgb(80, 165, 205)
                        paint.strokeWidth = 2f
                        canvas.drawLine(left + 4f, top + 9f, left + 13f, top + 9f, paint)
                        canvas.drawLine(left + 16f, top + 19f, left + 26f, top + 19f, paint)
                    }
                    5 -> {
                        paint.color = Color.rgb(30, 75, 38)
                        canvas.drawRect(left + 1f, top + 1f, left + tile - 1f, top + tile - 1f, paint)
                        paint.color = Color.rgb(65, 125, 52)
                        canvas.drawCircle(left + 9f, top + 12f, 7f, paint)
                        canvas.drawCircle(left + 20f, top + 10f, 8f, paint)
                        canvas.drawCircle(left + 15f, top + 22f, 7f, paint)
                    }
                }
            }
        }
    }

    private fun drawTankCell(canvas: Canvas, tank: Tank, color: Int) {
        val cx = boardX + tank.x * tile + tile / 2f
        val cy = boardY + tank.y * tile + tile / 2f
        drawTank(canvas, cx, cy, tank.direction, color, 1f)
        if (!tank.player && tank.type == EnemyType.ARMORED) {
            paint.color = Color.rgb(205, 220, 225)
            for (segment in 0 until tank.health.coerceAtLeast(0)) {
                canvas.drawRect(cx - 8f + segment * 6f, cy - 14f, cx - 4f + segment * 6f, cy - 11f, paint)
            }
        }
        if (tank.player && System.currentTimeMillis() < tank.shieldUntil) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2.5f
            paint.color = Color.rgb(90, 220, 255)
            canvas.drawCircle(cx, cy, 17f, paint)
            paint.style = Paint.Style.FILL
        }
        if (!tank.player && tank.type == EnemyType.FAST) {
            paint.color = Color.rgb(255, 235, 150)
            canvas.drawCircle(cx, cy + 11f, 2f, paint)
        }
    }

    private fun drawTank(canvas: Canvas, cx: Float, cy: Float, direction: Direction, color: Int, size: Float = 1f) {
        val halfW = 12f * size
        val halfH = 10f * size
        paint.color = Color.rgb(55, 62, 52)
        canvas.drawRoundRect(cx - halfW, cy - halfH, cx + halfW, cy + halfH, 3f, 3f, paint)
        paint.color = color
        canvas.drawRect(cx - halfW + 4f * size, cy - halfH + 3f * size, cx + halfW - 4f * size, cy + halfH - 3f * size, paint)
        paint.strokeWidth = 4f * size
        paint.color = color
        val (dx, dy) = delta(direction)
        canvas.drawLine(cx, cy, cx + dx * 15f * size, cy + dy * 15f * size, paint)
        canvas.drawCircle(cx, cy, 3f * size, paint)
    }

    private fun drawControls(canvas: Canvas) {
        drawDpad(canvas, 35f, "P1") { direction -> movePlayer(player, direction) }
        addButton(canvas, "FIRE P1", 45f, 405f, 145f, 48f) { fire(player, true) }
        if (mode == GameMode.COOP) {
            drawDpad(canvas, 755f, "P2") { direction -> movePlayer(player2, direction) }
            addButton(canvas, "FIRE P2", 770f, 405f, 145f, 48f) {
                player2?.let { fire(it, true) }
            }
        } else {
            addButton(canvas, "FIRE", 770f, 270f, 150f, 72f) { fire(player, true) }
        }
    }

    private fun drawDpad(canvas: Canvas, left: Float, label: String, move: (Direction) -> Unit) {
        paint.color = Color.rgb(170, 185, 150)
        paint.textSize = 14f
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText(label, left + 70f, 208f, paint)
        addButton(canvas, "▲", left + 48f, 218f, 48f, 42f) { move(Direction.UP) }
        addButton(canvas, "◀", left, 264f, 48f, 42f) { move(Direction.LEFT) }
        addButton(canvas, "▼", left + 48f, 310f, 48f, 42f) { move(Direction.DOWN) }
        addButton(canvas, "▶", left + 96f, 264f, 48f, 42f) { move(Direction.RIGHT) }
    }

    private fun drawTitle(canvas: Canvas, line1: String, line2: String) {
        paint.color = Color.rgb(220, 205, 135)
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = 34f
        paint.typeface = android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD)
        canvas.drawText(line1, designWidth / 2f, 42f, paint)
        if (line2.isNotBlank()) {
            paint.textSize = 16f
            paint.color = Color.rgb(155, 180, 130)
            canvas.drawText(line2, designWidth / 2f, 62f, paint)
        }
    }

    private fun addButton(
        canvas: Canvas,
        label: String,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        action: () -> Unit
    ) {
        val rect = RectF(x, y, x + w, y + h)
        paint.color = Color.rgb(49, 72, 47)
        canvas.drawRoundRect(rect, 8f, 8f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        paint.color = Color.rgb(150, 180, 110)
        canvas.drawRoundRect(rect, 8f, 8f, paint)
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(235, 225, 180)
        paint.textSize = 22f
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = android.graphics.Typeface.DEFAULT_BOLD
        canvas.drawText(label, rect.centerX(), rect.centerY() + 8f, paint)
        buttonRects += rect to action
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val index = event.actionIndex
                val pointerId = event.getPointerId(index)
                val x = (event.getX(index) - offsetX) / scale
                val y = (event.getY(index) - offsetY) / scale
                if (screen == Screen.GAME && !gameOver) {
                    val control = heldControlAt(x, y)
                    if (control != null) {
                        heldControls[pointerId] = control
                        val tank = if (control.player == 1) player else player2
                        if (control.firing) {
                            if (tank != null) fire(tank, true)
                        } else {
                            control.direction?.let { movePlayer(tank, it) }
                            if (control.player == 1) lastHeldMove1 = System.currentTimeMillis()
                            else lastHeldMove2 = System.currentTimeMillis()
                        }
                    } else {
                        buttonRects.firstOrNull { it.first.contains(x, y) }?.second?.invoke()
                    }
                } else {
                    buttonRects.firstOrNull { it.first.contains(x, y) }?.second?.invoke()
                }
                invalidate()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                heldControls.remove(event.getPointerId(event.actionIndex))
                if (event.actionMasked == MotionEvent.ACTION_UP) heldControls.clear()
            }
            MotionEvent.ACTION_CANCEL -> heldControls.clear()
        }
        return true
    }
}
