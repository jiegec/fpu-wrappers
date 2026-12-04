package fpuwrapper.yunsuan

import chisel3._
import chisel3.experimental.BundleLiterals._
import chisel3.simulator.EphemeralSimulator._
import fpuwrapper.FloatS
import org.scalatest.freespec.AnyFreeSpec

class IEEEFCmpTest extends AnyFreeSpec {
  for (stages <- 1 to 5) {
    s"IEEEFCmp of ${stages} stages should work" in {
      simulate(new IEEEFCmp(FloatS, 2, stages)) { dut =>
        dut.clock.step(16)

        def enqueueReq() = {
          dut.io.req.valid.poke(true.B)
          dut.clock.step(1)
          dut.io.req.valid.poke(false.B)
        }

        def expectResp()(x: IEEEFCmp => Unit) = {
          var cycles = 0
          while (dut.io.resp.valid.peek().litToBoolean == false) {
            dut.clock.step(1)
            cycles += 1
            assert(cycles < 100, "Response did not appear")
          }
          x(dut)
          dut.clock.step(1)
        }

        dut.io.req.bits.a(0).poke("h3f800000".U) // 1
        dut.io.req.bits.b(0).poke("h00000000".U) // 0
        dut.io.req.bits.a(1).poke("h42c80000".U) // 100
        dut.io.req.bits.b(1).poke("h42c60000".U) // 99
        dut.io.req.bits.op.poke(IEEEFCmpOp.EQ)
        enqueueReq()
        expectResp() { dut =>
          dut.io.resp.bits.res(0).expect("h00000000".U)
          dut.io.resp.bits.res(1).expect("h00000000".U)
        }

        dut.io.req.bits.a(0).poke("h00000000".U) // 0
        dut.io.req.bits.b(0).poke("h3f800000".U) // 1
        dut.io.req.bits.a(1).poke("h42c60000".U) // 99
        dut.io.req.bits.b(1).poke("h42c80000".U) // 100
        dut.io.req.bits.op.poke(IEEEFCmpOp.LT)
        enqueueReq()
        expectResp() { dut =>
          dut.io.resp.bits.res(0).expect("h00000001".U)
          dut.io.resp.bits.res(1).expect("h00000001".U)
        }

        dut.io.req.bits.op.poke(IEEEFCmpOp.LE)
        enqueueReq()
        expectResp() { dut =>
          dut.io.resp.bits.res(0).expect("h00000001".U)
          dut.io.resp.bits.res(1).expect("h00000001".U)
        }

        dut.io.req.bits.a(0).poke("hbf800000".U) // -1
        dut.io.req.bits.b(0).poke("h00000000".U) // 0
        dut.io.req.bits.a(1).poke("hc2c60000".U) // -99
        dut.io.req.bits.b(1).poke("hc2c80000".U) // -100
        dut.io.req.bits.op.poke(IEEEFCmpOp.LT)
        enqueueReq()
        expectResp() { dut =>
          dut.io.resp.bits.res(0).expect("h00000001".U)
          dut.io.resp.bits.res(1).expect("h00000000".U)
        }
      }
    }
  }
}
