package com.crowntave.checkers.core

import org.junit.Assert.assertEquals

fun pos(v: RulesSpec, diagram: String, toMove: Side = Side.LIGHT) = Position.parse(v, diagram, toMove)

fun moves(v: RulesSpec, diagram: String, toMove: Side = Side.LIGHT, huffing: Boolean = false): Set<String> =
    MoveGenerator.legalMoves(pos(v, diagram, toMove), huffing).map { it.notation(v) }.toSet()

fun assertMoves(v: RulesSpec, diagram: String, expected: Set<String>, toMove: Side = Side.LIGHT) =
    assertEquals("${v.shortName} legal moves", expected, moves(v, diagram, toMove))

fun find(v: RulesSpec, p: Position, notation: String, huffing: Boolean = false): Move =
    MoveGenerator.legalMoves(p, huffing).first { it.notation(v) == notation }

fun sq(v: RulesSpec, name: String): Int = v.sq(name.drop(1).toInt() - 1, name[0] - 'a')

fun matchFrom(v: RulesSpec, diagram: String, toMove: Side, huffing: Boolean = false, override: RulesSpec? = null) =
    Match(MatchConfig(v.id, GameMode.TWO_PLAYER, huffing = huffing), pos(override ?: v, diagram, toMove), override)

fun Match.playN(notation: String): MoveEvent = play(legalMoves().first { it.notation(spec) == notation })
