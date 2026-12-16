/**
 * Copyright (C) 2018 Hiwepy (http://hiwepy.io).
 * All Rights Reserved.
 *
 * @author <a href="https://github.com/partme-ai">PartMe.AI</a>
 */

package io.ddd4j.boot.akka;

/**
 * Akka Properties
 */
public class AkkaProperties {

    /**
     * Actor system name
     */
    private String name = "ddd4j-akka-system";

    /**
     * Enable akka auto configuration
     */
    private boolean enabled = true;

    /** {@return 名称} */
    public String getName() {
        return name;
    }

    /**
     * 设置名称。
     * @param name 参与者系统名称
     */
    public void setName(String name) {
        this.name = name;
    }

    /** {@return 启用标志} */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * 设置启用标志。
     * @param enabled 启用标志
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

}
