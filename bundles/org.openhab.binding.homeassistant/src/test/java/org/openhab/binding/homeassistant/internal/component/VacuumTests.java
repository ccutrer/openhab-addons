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
package org.openhab.binding.homeassistant.internal.component;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Set;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.openhab.binding.homeassistant.internal.actions.HomeAssistantVacuumThingActions;
import org.openhab.binding.homeassistant.internal.handler.HomeAssistantThingHandler;
import org.openhab.binding.mqtt.generic.values.PercentageValue;
import org.openhab.binding.mqtt.generic.values.TextValue;
import org.openhab.core.library.types.PercentType;
import org.openhab.core.library.types.StringType;
import org.openhab.core.types.UnDefType;

/**
 * Tests for {@link Vacuum}
 *
 * @author Anton Kharuzhy - Initial contribution
 */
@SuppressWarnings("null")
@NonNullByDefault
public class VacuumTests extends AbstractComponentTests {
    public static final String CONFIG_TOPIC = "vacuum/rockrobo_vacuum";
    private static final String SECOND_CONFIG_TOPIC = "vacuum/second";

    @Test
    public void testRoborockValetudo() {
        // @formatter:off
        var component = discoverComponent(configTopicToMqtt(CONFIG_TOPIC), """
                {\
                "name":"Rockrobo",\
                "unique_id":"rockrobo_vacuum",\
                "schema":"state",\
                "device":{\
                   "manufacturer":"Roborock",\
                   "model":"v1",\
                   "name":"rockrobo",\
                   "identifiers":["rockrobo"],\
                   "sw_version":"0.9.9"\
                },\
                "supported_features":["start","pause","stop","return_home","battery","status",\
                   "locate","clean_spot","fan_speed","send_command"],\
                "command_topic":"valetudo/rockrobo/command",\
                "state_topic":"valetudo/rockrobo/state",\
                "set_fan_speed_topic":"valetudo/rockrobo/set_fan_speed",\
                "fan_speed_list":["min","medium","high","max","mop"],\
                "send_command_topic":"valetudo/rockrobo/custom_command",\
                "json_attributes_topic":"valetudo/rockrobo/attributes"\
                }\
                """);
        // @formatter:on

        assertThat(component.channels.size(), is(6)); // command, state, fan speed, send command, battery, json attrs
        assertThat(component.getName(), is("Rockrobo"));
        verify(thingHandlerFactory, never()).registerService(any(), eq(HomeAssistantVacuumThingActions.class));
        assertChannel(component, Vacuum.COMMAND_CH_ID, "", "valetudo/rockrobo/command", "Command", TextValue.class);
        assertChannel(component, Vacuum.STATE_CH_ID, "valetudo/rockrobo/state", "", "State", TextValue.class);
        assertChannel(component, Vacuum.FAN_SPEED_CH_ID, "valetudo/rockrobo/state", "valetudo/rockrobo/set_fan_speed",
                "Fan Speed", TextValue.class);
        assertChannel(component, Vacuum.CUSTOM_COMMAND_CH_ID, "", "valetudo/rockrobo/custom_command", "Custom Command",
                TextValue.class);
        assertChannel(component, Vacuum.BATTERY_LEVEL_CH_ID, "valetudo/rockrobo/state", "", "Battery Level",
                PercentageValue.class);
        assertChannel(component, Vacuum.JSON_ATTRIBUTES_CH_ID, "valetudo/rockrobo/attributes", "", "JSON Attributes",
                TextValue.class);

        linkAllChannels(component);

        assertState(component, Vacuum.STATE_CH_ID, UnDefType.NULL);
        assertState(component, Vacuum.FAN_SPEED_CH_ID, UnDefType.NULL);
        assertState(component, Vacuum.BATTERY_LEVEL_CH_ID, UnDefType.NULL);
        assertState(component, Vacuum.JSON_ATTRIBUTES_CH_ID, UnDefType.NULL);

        // @formatter:off
        String jsonValue;
        publishMessage("valetudo/rockrobo/attributes", jsonValue = """
                {\
                "mainBrush":"245.1",\
                "sideBrush":"145.1",\
                "filter":"95.1",\
                "sensor":"0.0",\
                "currentCleanTime":"52.0",\
                "currentCleanArea":"46.7",\
                "cleanTime":"54.9",\
                "cleanArea":"3280.9",\
                "cleanCount":84,\
                "last_run_stats":{\
                   "startTime":1633257319000,\
                   "endTime":1633260439000,\
                   "duration":3120,\
                   "area":"46.7",\
                   "errorCode":0,\
                   "errorDescription":"No error",\
                   "finishedFlag":true\
                },\
                "last_bin_out":2147483647000,\
                "state":"docked",\
                "valetudo_state":{\
                   "id":8,\
                   "name":"Charging"\
                },\
                "last_bin_full":0\
                }\
                """);
        // @formatter:on

        // @formatter:off
        publishMessage("valetudo/rockrobo/state", """
                {\
                "state":"docked",\
                "battery_level":100,\
                "fan_speed":"max"\
                }\
                """);
        // @formatter:on

        assertState(component, Vacuum.STATE_CH_ID, new StringType(Vacuum.STATE_DOCKED));
        assertState(component, Vacuum.FAN_SPEED_CH_ID, new StringType("max"));
        assertState(component, Vacuum.BATTERY_LEVEL_CH_ID, new PercentType(100));
        assertState(component, Vacuum.JSON_ATTRIBUTES_CH_ID, new StringType(jsonValue));

        component.getChannel(Vacuum.COMMAND_CH_ID).getState().publishValue(new StringType("start"));
        assertPublished("valetudo/rockrobo/command", "start");

        // @formatter:off
        publishMessage("valetudo/rockrobo/state", """
                {\
                "state":"cleaning",\
                "battery_level":99,\
                "fan_speed":"max"\
                }\
                """);
        // @formatter:on

        assertState(component, Vacuum.STATE_CH_ID, new StringType(Vacuum.STATE_CLEANING));
        assertState(component, Vacuum.FAN_SPEED_CH_ID, new StringType("max"));
        assertState(component, Vacuum.BATTERY_LEVEL_CH_ID, new PercentType(99));
        assertState(component, Vacuum.JSON_ATTRIBUTES_CH_ID, new StringType(jsonValue));

        component.getChannel(Vacuum.FAN_SPEED_CH_ID).getState().publishValue(new StringType("medium"));
        assertPublished("valetudo/rockrobo/set_fan_speed", "medium");

        // @formatter:off
        publishMessage("valetudo/rockrobo/state", """
                {\
                "state":"returning",\
                "battery_level":80,\
                "fan_speed":"medium"\
                }\
                """);
        // @formatter:on

        assertState(component, Vacuum.STATE_CH_ID, new StringType(Vacuum.STATE_RETURNING));
        assertState(component, Vacuum.FAN_SPEED_CH_ID, new StringType("medium"));
        assertState(component, Vacuum.BATTERY_LEVEL_CH_ID, new PercentType(80));
        assertState(component, Vacuum.JSON_ATTRIBUTES_CH_ID, new StringType(jsonValue));
    }

    @Test
    void publishesRawSegmentCommands() {
        discoverComponent(configTopicToMqtt(CONFIG_TOPIC), """
                {
                  "unique_id":"rockrobo_vacuum",
                  "state_topic":"vacuum/state",
                  "encoding":"",
                  "clean_segments_command_topic":"vacuum/clean_segments",
                  "clean_segments_command_template":"{{ (value | join(',')).encode('utf-8') }}"
                }
                """);
        var handler = ArgumentCaptor.forClass(HomeAssistantThingHandler.class);
        verify(thingHandlerFactory).registerService(handler.capture(), eq(HomeAssistantVacuumThingActions.class));
        var actions = new HomeAssistantVacuumThingActions();
        actions.setThingHandler(handler.getValue());
        actions.cleanSegments(List.of("16", "17"));
        assertPublished("vacuum/clean_segments", "16,17");
    }

    @Test
    void exposesSegmentsAndPublishesCleaningCommands() {
        var vacuum = discoverComponent(configTopicToMqtt(CONFIG_TOPIC), """
                {
                  "unique_id":"rockrobo_vacuum",
                  "state_topic":"vacuum/state",
                  "cln_segmnts_cmd_t":"vacuum/clean_segments"
                }
                """);
        assertChannel(vacuum, Vacuum.SEGMENTS_CH_ID, "vacuum/state", "", "Segments", TextValue.class);
        assertThat(vacuum.getChannel(Vacuum.SEGMENTS_CH_ID).getStateDescription().isReadOnly(), is(true));
        linkChannel(vacuum, Vacuum.SEGMENTS_CH_ID);
        publishMessage("vacuum/state", """
                {"state":"docked","segments":{"16":"Kitchen","17":"Hallway"}}
                """);
        var segments = new StringType("{\"16\": \"Kitchen\", \"17\": \"Hallway\"}");
        assertState(vacuum, Vacuum.SEGMENTS_CH_ID, segments);
        publishMessage("vacuum/state", """
                {"state":"cleaning"}
                """);
        assertState(vacuum, Vacuum.SEGMENTS_CH_ID, segments);

        var handler = ArgumentCaptor.forClass(HomeAssistantThingHandler.class);
        verify(thingHandlerFactory).registerService(handler.capture(), eq(HomeAssistantVacuumThingActions.class));
        var actions = new HomeAssistantVacuumThingActions();
        actions.setThingHandler(handler.getValue());

        assertThrows(IllegalArgumentException.class, () -> actions.cleanSegments("[16]"));
        assertThrows(IllegalArgumentException.class, () -> actions.cleanSegments("['16']"));
        assertNothingPublished("vacuum/clean_segments");
        actions.cleanSegments("[\"16\",\"17\"]");
        assertPublished("vacuum/clean_segments", "[\"16\",\"17\"]");
        actions.cleanSegments(List.of("17"));
        assertPublished("vacuum/clean_segments", "[\"17\"]");

        var second = discoverComponent(configTopicToMqtt(SECOND_CONFIG_TOPIC), """
                {
                  "unique_id":"second",
                  "clean_segments_command_topic":"vacuum/second/clean_segments",
                  "clean_segments_command_template":"{{ {'rooms': value} | to_json }}"
                }
                """);
        assertThrows(IllegalArgumentException.class, () -> actions.cleanSegments(List.of("16")));
        assertNothingPublished("vacuum/second/clean_segments");
        HomeAssistantVacuumThingActions.cleanSegments(actions, List.of("16"), second.getComponentId());
        assertPublished("vacuum/second/clean_segments", "{\"rooms\": [\"16\"]}");
    }

    @Override
    protected Set<String> getConfigTopics() {
        return Set.of(CONFIG_TOPIC, SECOND_CONFIG_TOPIC);
    }
}
