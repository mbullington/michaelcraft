{
  description = "Flake for Minecraft Mod Development.";

  inputs.nixpkgs.url = "nixpkgs/nixpkgs-unstable";

  outputs =
    inputs:
    let
      system = "x86_64-linux";
      pkgs = inputs.nixpkgs.legacyPackages.${system};
    in
    {
      devShell.${system} = pkgs.mkShell {
        name = "java-shell";
        buildInputs = with pkgs; [ zulu21 zulu8 ];

        # Native libraries required by LWJGL 3
        nativeBuildInputs = with pkgs; [
          glfw
          openal
          alsa-lib
          libpulseaudio
          libGL
          xorg.libX11
          xorg.libXcursor
          xorg.libXrandr
          xorg.libXi
          xorg.libXxf86vm
        ];

        shellHook = ''
          export JAVA_HOME=${pkgs.zulu21}
          PATH="${pkgs.zulu21}/bin:$PATH"

          # Gradle toolchain paths for NixOS (used by modified gradlew)
          export GRADLE_EXTRA_ARGS="-Porg.gradle.java.installations.paths=${pkgs.zulu8},${pkgs.zulu21}"

          # Set LD_LIBRARY_PATH for LWJGL native libraries
          export LD_LIBRARY_PATH="${pkgs.lib.makeLibraryPath [
            pkgs.glfw
            pkgs.openal
            pkgs.alsa-lib
            pkgs.libpulseaudio
            pkgs.libGL
            pkgs.xorg.libX11
            pkgs.xorg.libXcursor
            pkgs.xorg.libXrandr
            pkgs.xorg.libXi
            pkgs.xorg.libXxf86vm
          ]}:$LD_LIBRARY_PATH"
        '';
      };
    };
}
