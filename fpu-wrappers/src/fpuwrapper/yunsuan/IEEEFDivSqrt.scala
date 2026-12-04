package fpuwrapper.yunsuan

import chisel3._
import chisel3.util._
import fpuwrapper.EmitChiselModule
import fpuwrapper.FloatType

object IEEEFDivSqrtOp extends ChiselEnum {
  val DIV = Value
  val SQRT = Value

  val NOP = DIV
}

class IEEEFDivSqrtRequest(val floatType: FloatType, val lanes: Int)
    extends Bundle {
  val op = IEEEFDivSqrtOp()
  val a = Vec(lanes, UInt(floatType.width().W))
  val b = Vec(lanes, UInt(floatType.width().W))
}

class IEEEFDivSqrtResponse(val floatType: FloatType, val lanes: Int)
    extends Bundle {
  val res = Vec(lanes, UInt(floatType.width().W))
  val exc = Vec(lanes, Bits(5.W))
}

class IEEEFDivSqrt(val floatType: FloatType, val lanes: Int) extends Module {
  val io = IO(new Bundle {
    val req = Flipped(Decoupled(new IEEEFDivSqrtRequest(floatType, lanes)))
    val resp = Valid(new IEEEFDivSqrtResponse(floatType, lanes))
  })

  val results = for (i <- 0 until lanes) yield {
    val divSqrt = Module(new yunsuan.vector.VectorFloatDivider)
    divSqrt.suggestName(s"div_sqrt_${floatType.kind()}_${i}")
    divSqrt.io.start_valid_i := io.req.valid
    divSqrt.io.flush_i := false.B
    divSqrt.io.fp_format_i := Yunsuan.fpFormat(floatType)
    divSqrt.io.opa_i := Yunsuan.box(io.req.bits.a(i), floatType)
    divSqrt.io.opb_i := Yunsuan.box(io.req.bits.b(i), floatType)
    divSqrt.io.frs2_i := 0.U
    divSqrt.io.frs1_i := 0.U
    divSqrt.io.is_frs2_i := false.B
    divSqrt.io.is_frs1_i := false.B
    divSqrt.io.is_vec_i := false.B
    divSqrt.io.is_sqrt_i := io.req.bits.op === IEEEFDivSqrtOp.SQRT
    divSqrt.io.rm_i := 0.U
    divSqrt.io.fp_aIsFpCanonicalNAN := false.B
    divSqrt.io.fp_bIsFpCanonicalNAN := false.B
    divSqrt.io.finish_ready_i := true.B

    val resultReg = Reg(UInt(floatType.width().W))
    val exceptionReg = Reg(UInt(5.W))
    val resultValidReg = RegInit(false.B)
    val done = Wire(Bool())
    when(divSqrt.io.finish_valid_o) {
      resultReg := divSqrt.io.fpdiv_res_o(floatType.width() - 1, 0)
      exceptionReg := divSqrt.io.fflags_o(4, 0)
      resultValidReg := true.B
    }
    when(done) {
      resultValidReg := false.B
    }

    (
      resultReg,
      exceptionReg,
      resultValidReg,
      done,
      divSqrt.io.start_ready_o
    )
  }

  io.req.ready := results.map(_._5).reduce(_ && _)

  val resValid = results.map(_._3).reduce(_ && _)
  for (lane <- results) {
    lane._4 := resValid
  }

  io.resp.valid := resValid
  io.resp.bits.res := VecInit(results.map(_._1))
  io.resp.bits.exc := VecInit(results.map(_._2))
}

object IEEEFDivSqrt extends EmitChiselModule {
  emitChisel(
    (floatType, lanes, _) => new IEEEFDivSqrt(floatType, lanes),
    "IEEEFDivSqrt",
    "yunsuan",
    allStages = Seq(1)
  )
}
