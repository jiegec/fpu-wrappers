{ pkgs ? import (fetchTarball "https://github.com/NixOS/nixpkgs/archive/ddb397fda8b255035d717e1d2b9170f57a8edfc7.tar.gz") {}
}:

pkgs.mkShell {
  buildInputs = with pkgs; [
    circt
    mill
    boost
    iverilog
    verilator
  ];
}
