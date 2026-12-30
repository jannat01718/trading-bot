package com.sniperbot.app.strategy

import com.sniperbot.app.data.db.Position
import com.sniperbot.app.data.db.PositionStore
import com.sniperbot.app.executor.PaperExecutor
import com.sniperbot.app.executor.Reserves
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.math.BigDecimal

class PaperExecutorTest {
    private class Memory : PositionStore {
        val rows = mutableListOf<Position>()
        override suspend fun insert(row: Position): Long {
            val id = rows.size + 1L
            rows += row.copy(id = id)
            return id
        }
        override suspend fun update(row: Position) { rows[(row.id - 1).toInt()] = row }
        override suspend fun open() = rows.filter { it.closedAt == null }
        override suspend fun countFor(mint: String) = rows.count { it.mint == mint }
    }

    private fun pool(sol: String) = Reserves(BigDecimal(sol), BigDecimal("1000000"))

    @Test fun buyOnceThenStopLoss() = runBlocking {
        val store = Memory()
        val paper = PaperExecutor(store)
        assertNotNull(paper.buy("m", BigDecimal("0.05"), pool("100"), 0, false))
        assertNull(paper.buy("m", BigDecimal("0.05"), pool("100"), 0, false))
        assertEquals(ExitReason.STOP_LOSS, paper.onPrice("m", pool("50"), 1000)?.reason)
        assertTrue(store.open().isEmpty())
        assertTrue(BigDecimal(store.rows[0].receivedSol) < BigDecimal(store.rows[0].costSol))
    }
}
