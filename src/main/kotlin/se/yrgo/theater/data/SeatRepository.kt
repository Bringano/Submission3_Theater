package se.yrgo.theater.data

import org.springframework.data.jpa.repository.JpaRepository
import se.yrgo.theater.domain.Seat

interface SeatRepository : JpaRepository<Seat, Long> {
    fun findBySeatRowAndNum(seatRow: Char, num: Int): Seat

    fun findBySeatRow(seatRow: Char): List<Seat>
}