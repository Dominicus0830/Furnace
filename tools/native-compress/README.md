# 네이티브 압축 (libdeflate)

서버가 청크·패킷을 zlib 으로 압축하고 저장된 청크를 풀 때 쓰는 네이티브 파일의 소스와 빌드법.
결과물은 `furnace-server/src/main/resources/META-INF/native/` 에 커밋돼 있고 서버 jar 에 그대로 실린다(내려받지 않는다).

- `libdeflate-1.25/`: https://github.com/ebiggers/libdeflate 릴리스 `libdeflate-1.25.tar.gz`
  (sha256 `fed5cd22f00f30cc4c2e5329f94e2b8a901df9fa45ee255cb70e2b0b42344477`)에서 라이브러리 소스만 남긴 것. 고치지 않았다. MIT.
- `jni/`: 자바에서 부르는 얇은 껍데기(GPL-3.0). 자바 쪽은 `org.domi.furnace.server.compress.NativeDeflate`.
  `furnace_memory.c` 만은 압축이 아니라 메모리 일이다: 힙에 큰 메모리 페이지를 부탁하는 `org.domi.furnace.server.mem.HugePages` 가 부른다(리눅스 전용, 다른 곳에서는 실패를 돌려준다).
- `build.sh`: 여섯 파일을 한 기계에서 만든다. 같은 zig 판이면 바이트가 같다.

```
pip install ziglang==0.17.1
ZIG="python3 -m ziglang" tools/native-compress/build.sh
```

소스를 바꾸면 다시 빌드해 결과물까지 함께 커밋한다. `.github/workflows/native-compress.yml` 이 다시 빌드한 바이트가 커밋한 것과 같은지,
리눅스(glibc·Alpine)·Windows·macOS 의 x86_64·ARM 에서 정말 읽히는지 본다. `NativeDeflateTest` 는 해시만 본다.

네이티브를 못 쓰는 곳(다른 CPU·운영체제, 임시 폴더가 noexec)에서는 `java.util.zip` 으로 돌아간다. 일부러 끄려면 `-Dfurnace.nativeCompression=false`.
