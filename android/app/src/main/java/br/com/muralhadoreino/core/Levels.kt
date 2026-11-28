package br.com.muralhadoreino.core

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

data class P(val x: Float, val y: Float) {
    fun dist(o: P) = hypot(x - o.x, y - o.y)
    fun dist(ox: Float, oy: Float) = hypot(x - ox, y - oy)
}

/** Caminho dos inimigos: uma linha quebrada da entrada até o castelo. */
class Path(val points: List<P>) {
    private val seg = FloatArray(points.size - 1) { points[it].dist(points[it + 1]) }
    val length = seg.sum()

    fun at(d: Float): P {
        var rest = d.coerceIn(0f, length)
        for (i in seg.indices) {
            if (rest <= seg[i] || i == seg.lastIndex) {
                val t = if (seg[i] == 0f) 0f else (rest / seg[i]).coerceIn(0f, 1f)
                val a = points[i]; val b = points[i + 1]
                return P(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)
            }
            rest -= seg[i]
        }
        return points.last()
    }

    /** Distância de um ponto até o caminho. */
    fun distanceTo(x: Float, y: Float): Float {
        var best = Float.MAX_VALUE
        for (i in seg.indices) {
            val a = points[i]; val b = points[i + 1]
            val dx = b.x - a.x; val dy = b.y - a.y
            val l2 = dx * dx + dy * dy
            val t = if (l2 == 0f) 0f else (((x - a.x) * dx + (y - a.y) * dy) / l2).coerceIn(0f, 1f)
            best = min(best, hypot(x - (a.x + dx * t), y - (a.y + dy * t)))
        }
        return best
    }
}

class Group(val kind: EnemyKind, val count: Int, val interval: Float, val delay: Float)
class Wave(val groups: List<Group>)

enum class Theme(val nome: String) { PRADARIA("Pradaria"), FLORESTA("Floresta"), DESERTO("Deserto"), NEVE("Neve"), SOMBRIO("Terras Sombrias") }

class LevelDef(
    val number: Int,
    val nome: String,
    val theme: Theme,
    val path: Path,
    val slots: List<P>,
    val waves: List<Wave>,
    val boss: EnemyKind?,
)

object Levels {
    const val COUNT = 50
    val CASTLE = P(4.5f, 15.2f)

    private val nomes = listOf(
        // Pradaria
        "Vale Verde", "Ponte Velha", "Campos de Trigo", "Moinho Quieto", "Toca do Ogro",
        "Colinas Ventosas", "Vila Queimada", "Passagem Estreita", "Serpente de Pedra", "Fúria do Rei Troll",
        // Floresta
        "Trilha dos Cervos", "Bosque Sombrio", "Raízes Antigas", "Clareira da Lua", "Ninho do Ogro",
        "Rio de Musgo", "Carvalho Oco", "Teia Escura", "Coração da Mata", "Despertar do Golem",
        // Deserto
        "Dunas Douradas", "Oásis Perdido", "Ruínas do Sol", "Vale dos Ossos", "Arena de Areia",
        "Cânion Vermelho", "Tempestade Seca", "Templo Enterrado", "Mar de Areia", "Asas de Fogo",
        // Neve
        "Pico Gelado", "Lago Congelado", "Vila do Inverno", "Passo da Nevasca", "Caverna de Gelo",
        "Fortaleza Branca", "Uivo do Norte", "Geleira Rachada", "Ponte de Gelo", "Cavaleiro Sombrio",
        // Sombrio
        "Portão Negro", "Pântano Maldito", "Torres em Ruína", "Campo de Cinzas", "Cripta Antiga",
        "Rio de Lava", "Castelo Caído", "Trono Partido", "Último Bastião", "Lorde Demônio",
    )

    private val handmade: List<List<Pair<Float, Float>>> = listOf(
        listOf(4.5f to -0.5f, 4.5f to 4f, 2f to 4f, 2f to 8f, 7f to 8f, 7f to 12f, 4.5f to 12f, 4.5f to 15.2f),
        listOf(1.5f to -0.5f, 1.5f to 5f, 7.5f to 5f, 7.5f to 9f, 1.5f to 9f, 1.5f to 13f, 4.5f to 13f, 4.5f to 15.2f),
        listOf(7.5f to -0.5f, 7.5f to 3f, 1.5f to 3f, 1.5f to 6.5f, 7.5f to 6.5f, 7.5f to 10f, 1.5f to 10f, 1.5f to 13.5f, 4.5f to 13.5f, 4.5f to 15.2f),
        listOf(4.5f to -0.5f, 4.5f to 2.5f, 1.5f to 5f, 7.5f to 8f, 1.5f to 11f, 4.5f to 13.5f, 4.5f to 15.2f),
        listOf(1.5f to -0.5f, 1.5f to 11.5f, 4.5f to 11.5f, 4.5f to 3.5f, 7.5f to 3.5f, 7.5f to 13.5f, 4.5f to 13.5f, 4.5f to 15.2f),
        listOf(9.5f to 2.5f, 2f to 2.5f, 2f to 6f, 6.5f to 6f, 6.5f to 9.5f, 2.5f to 9.5f, 2.5f to 13f, 4.5f to 13f, 4.5f to 15.2f),
        listOf(-0.5f to 3f, 6f to 3f, 6f to 5.5f, 3f to 5.5f, 3f to 8f, 7.5f to 8f, 7.5f to 11f, 1.5f to 11f, 1.5f to 14f, 4.5f to 14f, 4.5f to 15.2f),
        listOf(4.5f to -0.5f, 4.5f to 6f, 1.5f to 9f, 4.5f to 12f, 4.5f to 15.2f),
        listOf(1f to -0.5f, 1f to 3f, 8f to 3f, 8f to 6f, 1f to 6f, 1f to 9f, 8f to 9f, 8f to 12f, 4.5f to 12f, 4.5f to 15.2f),
        listOf(-0.5f to 2f, 7.5f to 2f, 7.5f to 5f, 1.5f to 5f, 1.5f to 8f, 7.5f to 8f, 7.5f to 11f, 1.5f to 11f, 1.5f to 13.5f, 4.5f to 13.5f, 4.5f to 15.2f),
    )

    private val cache = HashMap<Int, LevelDef>()

    fun get(n: Int): LevelDef = cache.getOrPut(n) {
        var path: Path
        var slots: List<P>
        if (n <= handmade.size) {
            path = Path(handmade[n - 1].map { P(it.first, it.second) })
            slots = slotsFor(path)
        } else {
            var seed = n * 7349 + 11
            while (true) {
                path = generatePath(Random(seed))
                slots = slotsFor(path)
                if (slots.size >= 10 && path.length in 24f..48f) break
                seed += 101
            }
        }
        val boss = when {
            n % 10 == 0 -> listOf(EnemyKind.REI_TROLL, EnemyKind.GOLEM, EnemyKind.DRAGAO, EnemyKind.CAVALEIRO_SOMBRIO, EnemyKind.LORDE_DEMONIO)[n / 10 - 1]
            n % 10 == 5 -> EnemyKind.OGRO_CHEFE
            else -> null
        }
        LevelDef(n, nomes[n - 1], Theme.entries[(n - 1) / 10], path, slots, wavesFor(n, boss), boss)
    }

    /** Caminho em zigue-zague com linhas, desvios na diagonal e entrada por cima ou pelo lado. */
    private fun generatePath(r: Random): Path {
        val rows = 3 + r.nextInt(3)
        val top = 2f + r.nextFloat()
        val bottom = 12.2f + r.nextFloat() * 1.2f
        val ys = List(rows) { i -> top + (bottom - top) * i / (rows - 1) + (r.nextFloat() - 0.5f) * 0.5f }
        fun edge(left: Boolean) = if (left) 0.9f + r.nextFloat() else 7.1f + r.nextFloat()
        var leftToRight = r.nextBoolean()
        val pts = ArrayList<P>()
        var x: Float
        when (r.nextInt(3)) {
            0 -> { x = edge(leftToRight); pts += P(x, -0.5f) }
            1 -> { x = if (leftToRight) -0.5f else 9.5f; pts += P(x, ys[0]) }
            else -> { pts += P(2f + r.nextFloat() * 5f, -0.5f); x = edge(leftToRight); pts += P(x, ys[0] - 1.2f) }
        }
        for (i in 0 until rows) {
            val y = ys[i]
            pts += P(x, y)
            val endX = edge(!leftToRight)
            if (r.nextFloat() < 0.3f && i < rows - 1) pts += P((x + endX) / 2f, y + 0.9f)
            pts += P(endX, y)
            x = endX
            leftToRight = !leftToRight
        }
        pts += P(4.5f, pts.last().y)
        if (pts.last().y < 14.0f) pts += P(4.5f, 14.2f)
        pts += CASTLE
        val clean = ArrayList<P>()
        for (p in pts) if (clean.isEmpty() || clean.last().dist(p) > 0.05f) clean += p
        return Path(clean)
    }

    /** Espaços de torre gerados ao lado do caminho, sem encostar nele nem uns nos outros. */
    private fun slotsFor(path: Path): List<P> {
        val cands = ArrayList<Pair<P, Float>>()
        var y = 1.9f
        while (y <= 13.9f) {
            var x = 0.75f
            while (x <= WORLD_W - 0.75f) {
                val d = path.distanceTo(x, y)
                if (d in 0.95f..1.55f) cands += P(x, y) to d
                x += 0.25f
            }
            y += 0.25f
        }
        cands.sortWith(compareBy({ it.second }, { it.first.y }, { it.first.x }))
        val out = ArrayList<P>()
        for ((p, _) in cands) {
            if (out.none { it.dist(p) < 1.35f }) out += p
            if (out.size >= 18) break
        }
        // o desenho do castelo (muralha + torres) cobre essa área: nada de espaço escondido atrás dele
        return out.filter { !(it.y > 12.2f && kotlin.math.abs(it.x - CASTLE.x) < 2.3f) }.sortedWith(compareBy({ it.y }, { it.x }))
    }

    fun wavesFor(level: Int, boss: EnemyKind?): List<Wave> {
        val n = min(16, 6 + level / 4)
        val c = min(level, 20)
        return List(n) { w ->
            val gs = ArrayList<Group>()
            var t = 0f
            fun add(k: EnemyKind, count: Int, interval: Float) {
                if (count <= 0) return
                gs += Group(k, count, interval, t)
                t += count * interval + 1.5f
            }
            add(EnemyKind.GOBLIN, 5 + w * 2 + c / 2, max(0.4f, 0.9f - c * 0.025f))
            if (level >= 2 && w % 2 == 1) add(EnemyKind.LOBO, 3 + w + c / 3, 0.45f)
            if (w >= 2) add(EnemyKind.ORC, (w - 1) + c / 3, 1.3f)
            if (level >= 8 && w % 3 == 2) add(EnemyKind.ESQUELETO, 3 + w / 2 + c / 4, 0.8f)
            if (level >= 3 && w >= 3 && w % 2 == 0) add(EnemyKind.MORCEGO, 3 + w / 2 + c / 4, 0.7f)
            if (level >= 12 && w >= 3 && w % 3 == 0) add(EnemyKind.XAMA, 1 + w / 4, 2f)
            if (level >= 4 && w >= 4) add(EnemyKind.OGRO, 1 + (w - 4) / 3 + c / 8, 3f)
            if (w == n - 1) {
                if (level == 1) add(EnemyKind.OGRO, 1, 1f)
                if (boss != null) add(boss, 1, 10f)
            }
            Wave(gs)
        }
    }

    /** Multiplicador de vida dos inimigos para a fase e a onda (dificuldade Normal). */
    fun hpScale(level: Int, wave: Int): Float {
        val base = 1f + 0.28f * (min(level, 10) - 1) + 0.17f * (level - 10).coerceIn(0, 20) + 0.32f * max(0, level - 30)
        return base * (1f + 0.05f * wave)
    }

    fun bossHpScale(level: Int) = Math.pow(hpScale(level, 0).toDouble(), 0.75).toFloat()
}
