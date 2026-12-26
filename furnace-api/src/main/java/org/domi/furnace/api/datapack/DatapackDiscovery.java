// 팩 저장소가 팩을 다시 찾을 때 플러그인 형식 어댑터에 건네는 손잡이(Paper LifecycleEvents.DATAPACK_DISCOVERY). 그 호출 동안만 쓴다.
package org.domi.furnace.api.datapack;

import java.nio.file.Path;
import java.util.Map;
import org.domi.furnace.api.text.Text;

public interface DatapackDiscovery {

    /** 지금까지 찾은 팩(이름 → 사본). 부를 때의 값이다. */
    Map<String, DataPacks.Pack> discovered();

    /** 찾은 팩 하나를 목록에서 뺀다. 있었으면 true. */
    boolean remove(String id);

    /**
     * 폴더 또는 zip 을 데이터 팩으로 더한다. 팩이 아니거나 pack.mcmeta 를 읽지 못하면 null.
     * required 면 늘 켜지고, top 이면 맨 위 쪽에, fixed 면 그 자리에 고정된다.
     */
    DataPacks.Pack add(String id, Text title, Path path, boolean required, boolean top, boolean fixed);
}
