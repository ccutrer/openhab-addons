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

import java.util.ArrayList;
import java.util.List;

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

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.Strictness;

/**
 * Automation action for cleaning specified MQTT vacuum segments.
 *
 * @author Cody Cutrer - Initial contribution
 */
@Component(scope = ServiceScope.PROTOTYPE, service = HomeAssistantVacuumThingActions.class)
@ThingActionsScope(name = "homeassistant-vacuum")
@NonNullByDefault
public class HomeAssistantVacuumThingActions implements ThingActions {
    private static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT).create();
    private static final String INVALID_SEGMENT_IDS = "Provide a non-empty JSON array of segment ID strings";

    private @Nullable HomeAssistantThingHandler handler;

    @Override
    public void setThingHandler(@Nullable ThingHandler handler) {
        this.handler = (HomeAssistantThingHandler) handler;
    }

    @Override
    public @Nullable ThingHandler getThingHandler() {
        return handler;
    }

    @RuleAction(label = "@text/cleanSegmentsActionLabel", description = "@text/cleanSegmentsActionDesc")
    public void cleanSegments(
            @ActionInput(name = "segmentIds", type = "java.lang.String", required = true, label = "@text/cleanSegmentsIdsLabel", description = "@text/cleanSegmentsIdsDesc") @Nullable String segmentIds,
            @ActionInput(name = "id", type = "java.lang.String", label = "@text/componentIdLabel", description = "@text/componentIdDesc") @Nullable String id) {
        if (segmentIds == null) {
            throw new IllegalArgumentException(INVALID_SEGMENT_IDS);
        }
        List<String> ids = new ArrayList<>();
        try {
            JsonElement parsed = JSON.fromJson(segmentIds, JsonElement.class);
            if (parsed == null || !parsed.isJsonArray()) {
                throw new IllegalArgumentException(INVALID_SEGMENT_IDS);
            }
            for (var entry : parsed.getAsJsonArray()) {
                if (!entry.isJsonPrimitive() || !entry.getAsJsonPrimitive().isString()) {
                    throw new IllegalArgumentException(INVALID_SEGMENT_IDS);
                }
                ids.add(entry.getAsString());
            }
        } catch (JsonParseException e) {
            throw new IllegalArgumentException(INVALID_SEGMENT_IDS, e);
        }
        cleanSegments(ids, id);
    }

    public void cleanSegments(String segmentIds) {
        cleanSegments(segmentIds, null);
    }

    public void cleanSegments(List<String> segmentIds) {
        cleanSegments(segmentIds, null);
    }

    public void cleanSegments(List<String> segmentIds, @Nullable String id) {
        List<String> ids = new ArrayList<>(segmentIds);
        if (ids.isEmpty() || !ids.stream().allMatch(String.class::isInstance)) {
            throw new IllegalArgumentException("Provide a non-empty list of segment ID strings");
        }
        HomeAssistantThingHandler handler = this.handler;
        if (handler == null) {
            throw new IllegalStateException("The vacuum action has no Thing handler");
        }
        handler.cleanSegments(ids, id == null || id.isBlank() ? null : id);
    }

    public static void cleanSegments(ThingActions actions, String segmentIds) {
        ((HomeAssistantVacuumThingActions) actions).cleanSegments(segmentIds);
    }

    public static void cleanSegments(ThingActions actions, String segmentIds, @Nullable String id) {
        ((HomeAssistantVacuumThingActions) actions).cleanSegments(segmentIds, id);
    }

    public static void cleanSegments(ThingActions actions, List<String> segmentIds) {
        ((HomeAssistantVacuumThingActions) actions).cleanSegments(segmentIds);
    }

    public static void cleanSegments(ThingActions actions, List<String> segmentIds, @Nullable String id) {
        ((HomeAssistantVacuumThingActions) actions).cleanSegments(segmentIds, id);
    }
}
