package org.mcbst.mixde;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class ServerConfig implements Serializable {
    public String remoteControlName = "minecraft:iron_ingot";
    public float remoteControlId = -1f;
    public float remoteControlRange = 64f;
    public float noControlRange = 16f;
    public List<VideoArea> areas = new ArrayList<>();
}
