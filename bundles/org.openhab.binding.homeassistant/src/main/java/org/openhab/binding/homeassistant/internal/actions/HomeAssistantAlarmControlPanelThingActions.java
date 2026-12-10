/*
 * Copyright (c) 2010-2026 Contributors to the openHAB project
 *
 * See the NOTICE file(s) distributed with this work for additional
 * information.
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License 2.0 which is available at
 * http://www.eclipse.org/legal/epl-2.0
 *
 * SPDX-License-Identifier: EPL-2.0
 */
package org.openhab.binding.homeassistant.internal.actions;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.openhab.binding.homeassistant.internal.handler.HomeAssistantThingHandler;
import org.openhab.core.automation.annotation.ActionInput;
import org.openhab.core.automation.annotation.RuleAction;
import org.openhab.core.thing.binding.ThingActions;
import org.openhab.core.thing.binding.ThingActionsScope;
import org.openhab.core.thing.binding.ThingHandler;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.ServiceScope;

/**
 * Automation action for MQTT alarm control panels.
 *
 * @author Cody Cutrer - Initial contribution
 */
@Component(scope = ServiceScope.PROTOTYPE, service = HomeAssistantAlarmControlPanelThingActions.class)
@ThingActionsScope(name = "homeassistant-alarm-control-panel")
@NonNullByDefault
public class HomeAssistantAlarmControlPanelThingActions implements ThingActions {
    private @Nullable HomeAssistantThingHandler handler;

    @Override
    public void setThingHandler(@Nullable ThingHandler handler) {
        this.handler = (HomeAssistantThingHandler) handler;
    }

    @Override
    public @Nullable ThingHandler getThingHandler() {
        return handler;
    }

    @RuleAction(label = "@text/alarmActionLabel", description = "@text/alarmActionDesc")
    public void alarmAction(
            @ActionInput(name = "action", type = "java.lang.String", label = "@text/alarmActionCommandLabel", description = "@text/alarmActionCommandDesc") String action,
            @ActionInput(name = "code", type = "java.lang.String", label = "@text/alarmActionCodeLabel", description = "@text/alarmActionCodeDesc") @Nullable String code,
            @ActionInput(name = "id", type = "java.lang.String", label = "@text/componentIdLabel", description = "@text/componentIdDesc") @Nullable String id) {
        HomeAssistantThingHandler handler = this.handler;
        if (handler == null) {
            throw new IllegalStateException("The alarm action has no Thing handler");
        }
        handler.alarmAction(action, code, id == null || id.isBlank() ? null : id);
    }

    public void alarmAction(String action, @Nullable String code) {
        alarmAction(action, code, null);
    }

    public static void alarmAction(ThingActions actions, String action, @Nullable String code) {
        ((HomeAssistantAlarmControlPanelThingActions) actions).alarmAction(action, code);
    }

    public static void alarmAction(ThingActions actions, String action, @Nullable String code, @Nullable String id) {
        ((HomeAssistantAlarmControlPanelThingActions) actions).alarmAction(action, code, id);
    }
}
