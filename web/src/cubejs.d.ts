declare module 'cubejs' {
  interface CubeJsInstance {
    solve(): string;
    move(str: string): this;
    asString(): string;
  }
  interface CubeJsStatic {
    new (): CubeJsInstance;
    initSolver(): void;
    fromString(facelets: string): CubeJsInstance;
  }
  const Cube: CubeJsStatic;
  export default Cube;
}
