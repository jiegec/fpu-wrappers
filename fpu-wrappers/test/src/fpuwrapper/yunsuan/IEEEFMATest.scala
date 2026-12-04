package fpuwrapper.yunsuan

import chisel3._
import chisel3.experimental.BundleLiterals._
import chisel3.simulator.EphemeralSimulator._
import fpuwrapper.FloatS
import org.scalatest.freespec.AnyFreeSpec

class IEEEFMATest extends AnyFreeSpec {
  for (stages <- 1 to 5) {
    s"IEEEFMA of ${stages} stages should work" in {
      simulate(new IEEEFMA(FloatS, 2, stages)) { dut =>
        dut.clock.step(16)

        def enqueueReq() = {
          dut.io.req.valid.poke(true.B)
          dut.clock.step(1)
          dut.io.req.valid.poke(false.B)
        }

        def expectResp()(x: IEEEFMA => Unit) = {
          var cycles = 0
          while (dut.io.resp.valid.peek().litToBoolean == false) {
            dut.clock.step(1)
            cycles += 1
            assert(cycles < 100, "Response did not appear")
          }
          x(dut)
          dut.clock.step(1)
        }

        dut.io.req.bits.operands(0)(0).poke("h3f800000".U) // 1
        dut.io.req.bits.operands(1)(0).poke("h40000000".U) // 2
        dut.io.req.bits.operands(2)(0).poke("h40400000".U) // 3
        dut.io.req.bits.operands(0)(1).poke("h40000000".U) // 2
        dut.io.req.bits.operands(1)(1).poke("h40400000".U) // 3
        dut.io.req.bits.operands(2)(1).poke("h40800000".U) // 4
        enqueueReq()
        expectResp() { dut =>
          dut.io.resp.bits.res(0).expect("h40a00000".U) // 5
          dut.io.resp.bits.res(1).expect("h41200000".U) // 10
        }
      }
    }
  }
}
