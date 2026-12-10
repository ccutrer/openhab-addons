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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

import java.util.Set;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.openhab.binding.homeassistant.internal.actions.HomeAssistantAlarmControlPanelThingActions;
import org.openhab.binding.homeassistant.internal.handler.HomeAssistantThingHandler;
import org.openhab.binding.mqtt.generic.values.TextValue;
import org.openhab.core.library.types.StringType;

/**
 * Tests for {@link AlarmControlPanel}
 *
 * @author Anton Kharuzhy - Initial contribution
 * @author Cody Cutrer - Alarm action coverage
 */
@SuppressWarnings("null")
@NonNullByDefault
public class AlarmControlPanelTests extends AbstractComponentTests {
    public static final String CONFIG_TOPIC = "alarm_control_panel/0x0000000000000000_alarm_control_panel_zigbee2mqtt";

    @Test
    public void testAlarmControlPanel() {
        // @formatter:off
        var component = discoverComponent(configTopicToMqtt(CONFIG_TOPIC),
                """
                { \
                  "availability": [ \
                    { \
                      "topic": "zigbee2mqtt/bridge/state" \
                    } \
                  ], \
                  "command_topic": "zigbee2mqtt/alarm/set/state", \
                  "device": { \
                    "identifiers": [ \
                      "zigbee2mqtt_0x0000000000000000" \
                    ], \
                    "manufacturer": "BestAlarmEver", \
                    "model": "Heavy duty super duper alarm", \
                    "name": "Alarm", \
                    "sw_version": "Zigbee2MQTT 1.18.2" \
                  }, \
                  "name": "alarm", \
                  "payload_arm_away": "ARM_AWAY_", \
                  "payload_arm_home": "ARM_HOME_", \
                  "payload_arm_night": "ARM_NIGHT_", \
                  "payload_arm_custom_bypass": "ARM_CUSTOM_BYPASS_", \
                  "payload_disarm": "DISARM_", \
                  "state_topic": "zigbee2mqtt/alarm/state" \
                } \
                """);
        // @formatter:on

        assertThat(component.channels.size(), is(1));
        assertThat(component.getName(), is("alarm"));

        assertChannel(component, AlarmControlPanel.STATE_CHANNEL_ID, "zigbee2mqtt/alarm/state", "", "alarm",
                TextValue.class);

        linkAllChannels(component);

        publishMessage("zigbee2mqtt/alarm/state", "armed_home");
        assertState(component, AlarmControlPanel.STATE_CHANNEL_ID, new StringType("armed_home"));
        publishMessage("zigbee2mqtt/alarm/state", "armed_away");
        assertState(component, AlarmControlPanel.STATE_CHANNEL_ID, new StringType("armed_away"));

        component.getChannel(AlarmControlPanel.STATE_CHANNEL_ID).getState().publishValue(new StringType("DISARM"));
        assertPublished("zigbee2mqtt/alarm/set/state", "DISARM_");
        component.getChannel(AlarmControlPanel.STATE_CHANNEL_ID).getState().publishValue(new StringType("ARM_AWAY"));
        assertPublished("zigbee2mqtt/alarm/set/state", "ARM_AWAY_");
        component.getChannel(AlarmControlPanel.STATE_CHANNEL_ID).getState().publishValue(new StringType("ARM_HOME"));
        assertPublished("zigbee2mqtt/alarm/set/state", "ARM_HOME_");
    }

    @ParameterizedTest
    @ValueSource(strings = { "ARM_HOME", "DISARM", "TRIGGER" })
    void testLocalCodeRequired(String action) {
        var component = discoverComponent(configTopicToMqtt(CONFIG_TOPIC), """
                {
                  "command_topic": "alarm/set",
                  "state_topic": "alarm/state",
                  "code": "00123",
                  "command_template": "{{ action }}:{{ code or '' }}"
                }
                """);
        var channel = component.getChannel(AlarmControlPanel.STATE_CHANNEL_ID).getState();
        var actions = alarmActions();

        channel.publishValue(new StringType(action)).join();
        actions.alarmAction(action, "123");
        assertNothingPublished("alarm/set");

        actions.alarmAction(action, "00123");
        assertPublished("alarm/set", action + ":00123");
    }

    @ParameterizedTest
    @ValueSource(strings = { "code_arm_required", "code_disarm_required", "code_trigger_required" })
    void testLocalCodeExemption(String flag) {
        var component = discoverComponent(configTopicToMqtt(CONFIG_TOPIC), """
                {
                  "command_topic": "alarm/set",
                  "state_topic": "alarm/state",
                  "code": "00123",
                  "%s": false
                }
                """.formatted(flag));
        var channel = component.getChannel(AlarmControlPanel.STATE_CHANNEL_ID).getState();
        var actions = alarmActions();
        for (String action : Set.of("ARM_AWAY", "DISARM", "TRIGGER")) {
            channel.publishValue(new StringType(action)).join();
            actions.alarmAction(action, "unused");
        }
        String exemptAction = switch (flag) {
            case "code_arm_required" -> "ARM_AWAY";
            case "code_disarm_required" -> "DISARM";
            default -> "TRIGGER";
        };
        for (String action : Set.of("ARM_AWAY", "DISARM", "TRIGGER")) {
            assertPublished("alarm/set", action, action.equals(exemptAction) ? 2 : 0);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = { "REMOTE_CODE", "REMOTE_CODE_TEXT" })
    void testRemoteCode(String codeMode) {
        var component = discoverComponent(configTopicToMqtt(CONFIG_TOPIC), """
                {
                  "command_topic": "alarm/set",
                  "state_topic": "alarm/state",
                  "code": "%s",
                  "command_template": "{{ action }}:{{ code }}",
                  "payload_disarm": "OFF",
                  "supported_features": ["arm_home"]
                }
                """.formatted(codeMode));
        var channel = component.getChannel(AlarmControlPanel.STATE_CHANNEL_ID).getState();
        var actions = alarmActions();

        channel.publishValue(new StringType("DISARM")).join();
        actions.alarmAction("DISARM", "");
        actions.alarmAction("TRIGGER", "00123");
        assertNothingPublished("alarm/set");

        actions.alarmAction("DISARM", "00123");
        assertPublished("alarm/set", "OFF:00123");
    }

    @Test
    void testRawAlarmCommand() {
        discoverComponent(configTopicToMqtt(CONFIG_TOPIC), """
                {
                  "command_topic": "alarm/set",
                  "state_topic": "alarm/state",
                  "encoding": "",
                  "code": "REMOTE_CODE",
                  "command_template": "{{ (action ~ ':' ~ code).encode('utf-8') }}"
                }
                """);
        var actions = alarmActions();
        actions.alarmAction("DISARM", null);
        assertNothingPublished("alarm/set");
        actions.alarmAction("DISARM", "00123");
        assertPublished("alarm/set", "DISARM:00123");
    }

    @Test
    void testActionSelectsPanelByComponentId() {
        discoverComponent(configTopicToMqtt(CONFIG_TOPIC), """
                {"command_topic": "alarm/set", "state_topic": "alarm/state"}
                """);
        var second = discoverComponent(configTopicToMqtt("alarm_control_panel/second"), """
                {"command_topic": "alarm/second/set", "state_topic": "alarm/second/state"}
                """);
        var actions = alarmActions();

        assertThrows(IllegalArgumentException.class, () -> actions.alarmAction("DISARM", null));
        HomeAssistantAlarmControlPanelThingActions.alarmAction(actions, "DISARM", null, second.getComponentId());
        assertNothingPublished("alarm/set");
        assertPublished("alarm/second/set", "DISARM");
    }

    private HomeAssistantAlarmControlPanelThingActions alarmActions() {
        var handler = ArgumentCaptor.forClass(HomeAssistantThingHandler.class);
        verify(thingHandlerFactory).registerService(handler.capture(),
                eq(HomeAssistantAlarmControlPanelThingActions.class));
        var actions = new HomeAssistantAlarmControlPanelThingActions();
        actions.setThingHandler(handler.getValue());
        return actions;
    }

    @Override
    protected Set<String> getConfigTopics() {
        return Set.of(CONFIG_TOPIC, "alarm_control_panel/second");
    }
}
