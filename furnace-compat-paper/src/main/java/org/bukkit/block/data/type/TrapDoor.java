// Paper API 1.21.1 TrapDoor (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.Openable;
import org.bukkit.block.data.Powerable;
import org.bukkit.block.data.Waterlogged;

public interface TrapDoor extends Bisected, Directional, Openable, Powerable, Waterlogged {
}
