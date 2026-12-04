package fpuwrapper.yunsuan

import chisel3._
import chisel3.util._
import fpuwrapper.{FloatType, FpKind}
import yunsuan.encoding.Opcode.Opcode
import yunsuan.encoding.Opcode.Opcodes.{FAluOpcode, FMacOpcode, FMiscOpcode}

/** Helpers for driving YunSuan's opcode-based scalar FPU modules. */
object Yunsuan {
  private val opcodeWidth = FMacOpcode.getWidth
  private val miscOpcodeWidth = FMiscOpcode.getWidth

  /** YunSuan's internal format encoding: 1 = fp16, 2 = fp32, 3 = fp64. */
  def fpFormat(floatType: FloatType): UInt = floatType.kind() match {
    case FpKind.H => 1.U
    case FpKind.S => 2.U
    case FpKind.D => 3.U
  }

  /** Box a narrow IEEE value the way YunSuan expects: upper bits set to one. */
  def box(x: UInt, floatType: FloatType): UInt = floatType.kind() match {
    case FpKind.H => Cat(Fill(48, 1.U), x)
    case FpKind.S => Cat(Fill(32, 1.U), x)
    case FpKind.D => x
  }

  def opcode(op: Opcode): UInt =
    op.encode.value.U(opcodeWidth.W)

  private def miscOpcode(op: Opcode): UInt =
    op.encode.value.U(miscOpcodeWidth.W)

  def fmadd(floatType: FloatType): UInt = floatType.kind() match {
    case FpKind.H => opcode(FMacOpcode.fmadd_fp16)
    case FpKind.S => opcode(FMacOpcode.fmadd_fp32)
    case FpKind.D => opcode(FMacOpcode.fmadd_fp64)
  }

  def fadd(floatType: FloatType): UInt = floatType.kind() match {
    case FpKind.H => opcode(FAluOpcode.fadd_fp16)
    case FpKind.S => opcode(FAluOpcode.fadd_fp32)
    case FpKind.D => opcode(FAluOpcode.fadd_fp64)
  }

  def fcmp(floatType: FloatType, op: IEEEFCmpOp.Type): UInt = {
    val (eq, lt, le, ltq, leq) = floatType.kind() match {
      case FpKind.H =>
        (
          FMiscOpcode.feq_fp16,
          FMiscOpcode.flt_fp16,
          FMiscOpcode.fle_fp16,
          FMiscOpcode.fltq_fp16,
          FMiscOpcode.fleq_fp16
        )
      case FpKind.S =>
        (
          FMiscOpcode.feq_fp32,
          FMiscOpcode.flt_fp32,
          FMiscOpcode.fle_fp32,
          FMiscOpcode.fltq_fp32,
          FMiscOpcode.fleq_fp32
        )
      case FpKind.D =>
        (
          FMiscOpcode.feq_fp64,
          FMiscOpcode.flt_fp64,
          FMiscOpcode.fle_fp64,
          FMiscOpcode.fltq_fp64,
          FMiscOpcode.fleq_fp64
        )
    }
    Mux1H(
      Seq(
        (op === IEEEFCmpOp.EQ) -> miscOpcode(eq),
        (op === IEEEFCmpOp.LT) -> miscOpcode(lt),
        (op === IEEEFCmpOp.LE) -> miscOpcode(le),
        (op === IEEEFCmpOp.LTQ) -> miscOpcode(ltq),
        (op === IEEEFCmpOp.LEQ) -> miscOpcode(leq)
      )
    )
  }
}
