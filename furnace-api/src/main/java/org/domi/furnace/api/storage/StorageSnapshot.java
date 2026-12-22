// 저장 백엔드의 백업 기준점 하나. {@link ChunkStorage#beginBackup}·{@link PlayerStorage#beginBackup} 가 만들고 서버의 백업(/furnace backup)이 쓴다.
package org.domi.furnace.api.storage;

import java.io.IOException;
import java.nio.file.Path;

public interface StorageSnapshot extends AutoCloseable {

    /** 기준점 때의 데이터를 directory(이미 있는 빈 폴더) 아래에 쓴다. 틱이 다시 돈 뒤 백업 스레드에서 불리니 오래 걸려도 된다. 형식은 백엔드 마음. */
    void writeTo(Path directory) throws IOException;

    /** 끝났다(성공·실패 모두 한 번). */
    @Override
    default void close() throws IOException {}
}
