package fpuwrapper.yunsuan

import chisel3._
import chisel3.util._
import fpuwrapper.EmitChiselModule
import fpuwrapper.FloatType

object IEEEFCmpOp extends ChiselEnum {
  val EQ = Value
  val LT = Value
  val LE = Value
  val LTQ = Value
  val LEQ = Value

  val NOP = EQ
}

class IEEEFCmpRequest(val floatType: FloatType, val lanes: Int) extends Bundle {
  val op = IEEEFCmpOp()
  val a = Vec(lanes, UInt(floatType.width().W))
  val b = Vec(lanes, UInt(floatType.width().W))
}

class IEEEFCmpResponse(val floatType: FloatType, val lanes: Int)
    extends Bundle {
  // result
  val res = Vec(lanes, UInt(floatType.width().W))
  // exception status
  val exc = Vec(lanes, Bits(5.W))
}

class IEEEFCmp(floatType: FloatType, lanes: Int, stages: Int) extends Module {
  val io = IO(new Bundle {
    val req = Flipped(Valid(new IEEEFCmpRequest(floatType, lanes)))
    val resp = Valid(new IEEEFCmpResponse(floatType, lanes))
  })

  val results = for (i <- 0 until lanes) yield {
    val cmp = Module(new yunsuan.fpu.FloatCompare)
    cmp.suggestName(s"cmp_${floatType.kind()}_${i}")
    cmp.io.src0 := Yunsuan.box(io.req.bits.a(i), floatType)
    cmp.io.src1 := Yunsuan.box(io.req.bits.b(i), floatType)
    cmp.io.opCode := Yunsuan.fcmp(floatType, io.req.bits.op)

    val res = RegEnable(cmp.io.result(0), io.req.valid)
    val exc = RegEnable(cmp.io.fflags, io.req.valid)
    (ShiftRegister(res, stages), ShiftRegister(exc, stages))
  }

  io.resp.valid := ShiftRegister(io.req.valid, stages + 1)
  io.resp.bits.res := VecInit(
    results.map(x => Cat(0.U((floatType.width() - 1).W), x._1))
  )
  io.resp.bits.exc := VecInit(results.map(_._2))
}

object IEEEFCmp extends EmitChiselModule {
  emitChisel(
    (floatType, lanes, stages) => new IEEEFCmp(floatType, lanes, stages),
    "IEEEFCmp",
    "yunsuan"
  )
}
