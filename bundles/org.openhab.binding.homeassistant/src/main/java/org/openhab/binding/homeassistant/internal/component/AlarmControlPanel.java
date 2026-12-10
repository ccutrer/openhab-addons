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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.graalvm.polyglot.Value;
import org.openhab.binding.homeassistant.internal.ComponentChannel;
import org.openhab.binding.homeassistant.internal.ComponentChannelType;
import org.openhab.binding.homeassistant.internal.HomeAssistantChannelTransformation;
import org.openhab.binding.homeassistant.internal.config.dto.EntityConfiguration;
import org.openhab.binding.mqtt.generic.values.TextValue;
import org.openhab.core.library.types.StringType;
import org.openhab.core.thing.type.AutoUpdatePolicy;

/**
 * A MQTT alarm control panel, following the https://www.home-assistant.io/components/alarm_control_panel.mqtt/
 * specification.
 *
 * Exposes the alarm state and publishes supported alarm commands.
 *
 * @author David Graeff - Initial contribution
 * @author Cody Cutrer - Alarm action and code validation
 */
@NonNullByDefault
public class AlarmControlPanel extends AbstractComponent<AlarmControlPanel.Configuration> {
    public static final String STATE_CHANNEL_ID = "state";
    public static final String SWITCH_DISARM_CHANNEL_ID = "disarm";
    public static final String SWITCH_ARM_HOME_CHANNEL_ID = "armhome";
    public static final String SWITCH_ARM_AWAY_CHANNEL_ID = "armaway";

    public static final String FEATURE_ARM_HOME = "arm_home";
    public static final String FEATURE_ARM_AWAY = "arm_away";
    public static final String FEATURE_ARM_NIGHT = "arm_night";
    public static final String FEATURE_ARM_VACATION = "arm_vacation";
    public static final String FEATURE_ARM_CUSTOM_BYPASS = "arm_custom_bypass";
    public static final String FEATURE_TRIGGER = "trigger";

    public static final String PAYLOAD_ARM_HOME = "ARM_HOME";
    public static final String PAYLOAD_ARM_AWAY = "ARM_AWAY";
    public static final String PAYLOAD_ARM_NIGHT = "ARM_NIGHT";
    public static final String PAYLOAD_ARM_VACATION = "ARM_VACATION";
    public static final String PAYLOAD_ARM_CUSTOM_BYPASS = "ARM_CUSTOM_BYPASS";
    public static final String PAYLOAD_DISARM = "DISARM";
    public static final String PAYLOAD_TRIGGER = "TRIGGER";

    public static final String STATE_ARMED_AWAY = "armed_away";
    public static final String STATE_ARMED_CUSTOM_BYPASS = "armed_custom_bypass";
    public static final String STATE_ARMED_HOME = "armed_home";
    public static final String STATE_ARMED_NIGHT = "armed_night";
    public static final String STATE_ARMED_VACATION = "armed_vacation";
    public static final String STATE_ARMING = "arming";
    public static final String STATE_DISARMED = "disarmed";
    public static final String STATE_DISARMING = "disarming";
    public static final String STATE_PENDING = "pending";
    public static final String STATE_TRIGGERED = "triggered";

    private static final Map<String, String> COMMAND_LABELS = Map.of(PAYLOAD_ARM_AWAY,
            "@text/command.alarm-control-panel.arm-away", PAYLOAD_ARM_HOME,
            "@text/command.alarm-control-panel.arm-home", PAYLOAD_ARM_NIGHT,
            "@text/command.alarm-control-panel.arm-night", PAYLOAD_ARM_VACATION,
            "@text/command.alarm-control-panel.arm-vacation", PAYLOAD_ARM_CUSTOM_BYPASS,
            "@text/command.alarm-control-panel.arm-custom-bypass", PAYLOAD_DISARM,
            "@text/command.alarm-control-panel.disarm", PAYLOAD_TRIGGER, "@text/command.alarm-control-panel.trigger");
    private static final Map<String, String> STATE_LABELS = Map.of(STATE_ARMED_AWAY,
            "@text/state.alarm-control-panel.armed-away", STATE_ARMED_CUSTOM_BYPASS,
            "@text/state.alarm-control-panel.armed-custom-bypass", STATE_ARMED_HOME,
            "@text/state.alarm-control-panel.armed-home", STATE_ARMED_NIGHT,
            "@text/state.alarm-control-panel.armed-night", STATE_ARMED_VACATION,
            "@text/state.alarm-control-panel.armed-vacation", STATE_ARMING, "@text/state.alarm-control-panel.arming",
            STATE_DISARMED, "@text/state.alarm-control-panel.disarmed", STATE_DISARMING,
            "@text/state.alarm-control-panel.disarming", STATE_PENDING, "@text/state.alarm-control-panel.pending",
            STATE_TRIGGERED, "@text/state.alarm-control-panel.triggered");

    private final Map<String, String> commands;
    private final ComponentChannel mqtt;
    private final @Nullable String configuredCode;
    private final boolean remoteCode;
    private final HomeAssistantChannelTransformation commandTemplate;

    /**
     * Configuration class for MQTT component
     */
    public static class Configuration extends EntityConfiguration {
        public Configuration(Map<String, @Nullable Object> config) {
            super(config, "MQTT Alarm");
        }

        List<String> getSupportedFeatures() {
            return getStringList("supported_features");
        }

        Value getCommandTemplate() {
            return getValue("command_template");
        }

        String getCommandTopic() {
            return getString("command_topic");
        }

        String getPayloadArmAway() {
            return getString("payload_arm_away");
        }

        String getPayloadArmHome() {
            return getString("payload_arm_home");
        }

        String getPayloadArmNight() {
            return getString("payload_arm_night");
        }

        String getPayloadArmVacation() {
            return getString("payload_arm_vacation");
        }

        String getPayloadArmCustomBypass() {
            return getString("payload_arm_custom_bypass");
        }

        String getPayloadDisarm() {
            return getString("payload_disarm");
        }

        String getPayloadTrigger() {
            return getString("payload_trigger");
        }

        boolean isRetain() {
            return getBoolean("retain");
        }

        String getStateTopic() {
            return getString("state_topic");
        }

        @Nullable
        Value getValueTemplate() {
            return getOptionalValue("value_template");
        }
    }

    public AlarmControlPanel(ComponentFactory.ComponentContext componentContext) {
        super(componentContext, Configuration.class);

        Map<String, String> stateEnum = new LinkedHashMap<>();
        stateEnum.put(STATE_DISARMED, STATE_DISARMED);
        stateEnum.put(STATE_TRIGGERED, STATE_TRIGGERED);
        stateEnum.put(STATE_ARMING, STATE_ARMING);
        stateEnum.put(STATE_DISARMING, STATE_DISARMING);
        stateEnum.put(STATE_PENDING, STATE_PENDING);

        Map<String, String> commandEnum = new LinkedHashMap<>();
        commandEnum.put(PAYLOAD_DISARM, config.getPayloadDisarm());
        List<String> supportedFeatures = config.getSupportedFeatures();
        if (supportedFeatures.contains(FEATURE_ARM_HOME)) {
            stateEnum.put(STATE_ARMED_HOME, STATE_ARMED_HOME);
            commandEnum.put(PAYLOAD_ARM_HOME, config.getPayloadArmHome());
        }
        if (supportedFeatures.contains(FEATURE_ARM_AWAY)) {
            stateEnum.put(STATE_ARMED_AWAY, STATE_ARMED_AWAY);
            commandEnum.put(PAYLOAD_ARM_AWAY, config.getPayloadArmAway());
        }
        if (supportedFeatures.contains(FEATURE_ARM_NIGHT)) {
            stateEnum.put(STATE_ARMED_NIGHT, STATE_ARMED_NIGHT);
            commandEnum.put(PAYLOAD_ARM_NIGHT, config.getPayloadArmNight());
        }
        if (supportedFeatures.contains(FEATURE_ARM_VACATION)) {
            stateEnum.put(STATE_ARMED_VACATION, STATE_ARMED_VACATION);
            commandEnum.put(PAYLOAD_ARM_VACATION, config.getPayloadArmVacation());
        }
        if (supportedFeatures.contains(FEATURE_ARM_CUSTOM_BYPASS)) {
            stateEnum.put(STATE_ARMED_CUSTOM_BYPASS, STATE_ARMED_CUSTOM_BYPASS);
            commandEnum.put(PAYLOAD_ARM_CUSTOM_BYPASS, config.getPayloadArmCustomBypass());
        }
        if (supportedFeatures.contains(FEATURE_TRIGGER)) {
            commandEnum.put(PAYLOAD_TRIGGER, config.getPayloadTrigger());
        }

        commands = Map.copyOf(commandEnum);
        configuredCode = config.getOptionalString("code");
        remoteCode = "REMOTE_CODE".equals(configuredCode) || "REMOTE_CODE_TEXT".equals(configuredCode);
        commandTemplate = new HomeAssistantChannelTransformation(getPython(), this, config.getCommandTemplate(), true);

        TextValue value = new TextValue(stateEnum, commandEnum, STATE_LABELS, COMMAND_LABELS);
        buildChannel(STATE_CHANNEL_ID, ComponentChannelType.STRING, value, "State",
                componentContext.getUpdateListener()).stateTopic(config.getStateTopic(), config.getValueTemplate())
                .withAutoUpdatePolicy(AutoUpdatePolicy.VETO)
                .commandRouter(command -> command instanceof StringType action ? alarmAction(action.toString(), null)
                        : CompletableFuture.completedFuture(false))
                .build();

        mqtt = buildChannel("mqtt", ComponentChannelType.STRING, new TextValue(), "Alarm MQTT",
                componentContext.getUpdateListener())
                .commandTopic(config.getCommandTopic(), config.isRetain(), config.getQos()).build(false);
        hiddenChannels.add(mqtt);
        finalizeChannels();
    }

    public CompletableFuture<Boolean> alarmAction(String action, @Nullable String code) {
        String payload = commands.get(action);
        if (payload == null) {
            return CompletableFuture.completedFuture(false);
        }
        String configuredCode = this.configuredCode;
        boolean codeRequired = switch (action) {
            case PAYLOAD_DISARM -> config.getBoolean("code_disarm_required");
            case PAYLOAD_TRIGGER -> config.getBoolean("code_trigger_required");
            default -> config.getBoolean("code_arm_required");
        };
        if (configuredCode != null && codeRequired
                && (remoteCode ? code == null || code.isEmpty() : !configuredCode.equals(code))) {
            return CompletableFuture.completedFuture(false);
        }

        Map<String, @Nullable Object> variables = new LinkedHashMap<>();
        variables.put("action", payload);
        variables.put("code", code);
        return switch (commandTemplate.transform(payload, variables)) {
            case String text -> mqtt.getState().publishValue(new StringType(text));
            case byte[] bytes -> mqtt.getState().publishRenderedBytes(bytes);
            case null, default -> CompletableFuture.completedFuture(false);
        };
    }
}
