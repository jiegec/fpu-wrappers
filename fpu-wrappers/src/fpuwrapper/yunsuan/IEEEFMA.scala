package fpuwrapper.yunsuan

import chisel3._
import chisel3.util._
import fpuwrapper.EmitChiselModule
import fpuwrapper.FloatType

class IEEEFMARequest(val floatType: FloatType, val lanes: Int) extends Bundle {
  val operands = Vec(3, Vec(lanes, UInt(floatType.width().W)))
}

class IEEEFMAResponse(val floatType: FloatType, val lanes: Int) extends Bundle {
  val res = Vec(lanes, UInt(floatType.width().W))
  val exc = Vec(lanes, Bits(5.W))
}

class IEEEFMA(floatType: FloatType, lanes: Int, stages: Int) extends Module {
  val io = IO(new Bundle {
    val req = Flipped(Valid(new IEEEFMARequest(floatType, lanes)))
    val resp = Valid(new IEEEFMAResponse(floatType, lanes))
  })

  val inputStages = stages / 2
  val outputStages = stages - inputStages
  // YunSuan's FloatFMA has three cycles of internal latency.
  val internalLatency = 3

  val validIn = ShiftRegister(io.req.valid, inputStages)
  val results = for (i <- 0 until lanes) yield {
    val fma = Module(new yunsuan.fpu.FloatFMA)
    fma.suggestName(s"fma_${floatType.kind()}_${i}")
    fma.io.fire := validIn
    fma.io.fp_a := ShiftRegister(
      Yunsuan.box(io.req.bits.operands(0)(i), floatType),
      inputStages
    )
    fma.io.fp_b := ShiftRegister(
      Yunsuan.box(io.req.bits.operands(1)(i), floatType),
      inputStages
    )
    fma.io.fp_c := ShiftRegister(
      Yunsuan.box(io.req.bits.operands(2)(i), floatType),
      inputStages
    )
    fma.io.rm := 0.U
    fma.io.op_code := Yunsuan.fmadd(floatType)
    fma.io.fp_aIsFpCanonicalNAN := false.B
    fma.io.fp_bIsFpCanonicalNAN := false.B
    fma.io.fp_cIsFpCanonicalNAN := false.B

    val res = ShiftRegister(fma.io.fp_result, outputStages)
    val exc = ShiftRegister(fma.io.fflags, outputStages)
    (res, exc)
  }

  io.resp.valid := ShiftRegister(
    io.req.valid,
    inputStages + internalLatency + outputStages
  )
  io.resp.bits.res := VecInit(results.map(_._1(floatType.width() - 1, 0)))
  io.resp.bits.exc := VecInit(results.map(_._2))
}

object IEEEFMA extends EmitChiselModule {
  emitChisel(
    (floatType, lanes, stages) => new IEEEFMA(floatType, lanes, stages),
    "IEEEFMA",
    "yunsuan"
  )
}
