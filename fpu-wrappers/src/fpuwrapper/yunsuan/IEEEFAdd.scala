package fpuwrapper.yunsuan

import chisel3._
import chisel3.util._
import fpuwrapper.EmitChiselModule
import fpuwrapper.FloatType

class IEEEFAddRequest(val floatType: FloatType, val lanes: Int) extends Bundle {
  val a = Vec(lanes, UInt(floatType.width().W))
  val b = Vec(lanes, UInt(floatType.width().W))
}

class IEEEFAddResponse(val floatType: FloatType, val lanes: Int)
    extends Bundle {
  val res = Vec(lanes, UInt(floatType.width().W))
  val exc = Vec(lanes, Bits(5.W))
}

class IEEEFAdd(floatType: FloatType, lanes: Int, stages: Int) extends Module {
  val io = IO(new Bundle {
    val req = Flipped(Valid(new IEEEFAddRequest(floatType, lanes)))
    val resp = Valid(new IEEEFAddResponse(floatType, lanes))
  })

  val inputStages = stages / 2
  val outputStages = stages - inputStages
  // YunSuan's FloatAdder has one cycle of internal latency.
  val internalLatency = 1

  val validIn = ShiftRegister(io.req.valid, inputStages)
  val results = for (i <- 0 until lanes) yield {
    val adder = Module(new yunsuan.fpu.FloatAdder)
    adder.suggestName(s"fadd_${floatType.kind()}_${i}")
    adder.io.fire := validIn
    adder.io.fp_a := ShiftRegister(
      Yunsuan.box(io.req.bits.a(i), floatType),
      inputStages
    )
    adder.io.fp_b := ShiftRegister(
      Yunsuan.box(io.req.bits.b(i), floatType),
      inputStages
    )
    adder.io.rm := 0.U
    adder.io.op_code := Yunsuan.fadd(floatType)
    adder.io.fp_aIsFpCanonicalNAN := false.B
    adder.io.fp_bIsFpCanonicalNAN := false.B

    val res = ShiftRegister(adder.io.fp_result, outputStages)
    val exc = ShiftRegister(adder.io.fflags, outputStages)
    (res, exc)
  }

  io.resp.valid := ShiftRegister(
    io.req.valid,
    inputStages + internalLatency + outputStages
  )
  io.resp.bits.res := VecInit(results.map(_._1(floatType.width() - 1, 0)))
  io.resp.bits.exc := VecInit(results.map(_._2))
}

object IEEEFAdd extends EmitChiselModule {
  emitChisel(
    (floatType, lanes, stages) => new IEEEFAdd(floatType, lanes, stages),
    "IEEEFAdd",
    "yunsuan"
  )
}
