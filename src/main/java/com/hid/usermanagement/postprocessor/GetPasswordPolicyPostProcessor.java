package com.hid.usermanagement.postprocessor;

import com.hid.util.HIDFabricConstants;
import com.konylabs.middleware.common.DataPostProcessor2;
import com.konylabs.middleware.controller.DataControllerRequest;
import com.konylabs.middleware.controller.DataControllerResponse;
import com.konylabs.middleware.dataobject.Param;
import com.konylabs.middleware.dataobject.Result;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.json.JSONObject;

public class GetPasswordPolicyPostProcessor implements DataPostProcessor2 {
    private static final Logger LOG = LogManager
            .getLogger(GetPasswordPolicyPostProcessor.class);

    private static final String PASSWORD_POLICY_SCHEMA = HIDFabricConstants.PASSWORD_POLICY_SCHEMA;
    private static final String PASSWORD_POLICY_KEY    =  HIDFabricConstants.PASSWORD_POLICY_KEY;

    @Override
    public Object execute(Result result, DataControllerRequest dataControllerRequest, DataControllerResponse dataControllerResponse)
            throws Exception {
        LOG.debug("HID : In GetPasswordPolicyPostProcessor");

        try {
            // Directly get ResponseBody from Result
            String responseBody = dataControllerResponse.getResponse();
            LOG.debug("HID : ResponseBody : {}", responseBody);

            // Parse ResponseBody as JSONObject
            JSONObject responseBodyJson = new JSONObject(responseBody);

            // Get the password schema block
            JSONObject passwordBlock = responseBodyJson.getJSONObject(PASSWORD_POLICY_SCHEMA);
            LOG.debug("HID : passwordBlock keys : {}", passwordBlock.keySet());

            // Normalize passwordpolicy -> passwordPolicy (generic, case-insensitive)
            // Auth sends "passwordPolicy" | Appliance sends "passwordpolicy"
            String matchedKey = null;
            for (String key : passwordBlock.keySet()) {
                if (key.equalsIgnoreCase(PASSWORD_POLICY_KEY)) {
                    matchedKey = key;
                    break;
                }
            }

            if (matchedKey == null) {
                LOG.error("HID : No passwordPolicy key found inside schema block");
                return result;
            }

            if (!matchedKey.equals(PASSWORD_POLICY_KEY)) {
                LOG.debug("HID : Normalizing key '{}' -> '{}'", matchedKey, PASSWORD_POLICY_KEY);
                passwordBlock.put(PASSWORD_POLICY_KEY, passwordBlock.getJSONObject(matchedKey));
                passwordBlock.remove(matchedKey);
            }

            // Extract passwordPolicy object
            JSONObject passwordPolicy = passwordBlock.getJSONObject(PASSWORD_POLICY_KEY);
            LOG.debug("HID : passwordPolicy : {}", passwordPolicy);

            // Extract disableThreshold
            // Appliance -> inside schema block | Auth -> inside ResponseBody root
            String disableThreshold = "";
            if (passwordBlock.has("disableThreshold")) {
                disableThreshold = passwordBlock.optString("disableThreshold", "");
                LOG.debug("HID : disableThreshold found in schema block (Appliance) : {}", disableThreshold);
            } else if (responseBodyJson.has("disableThreshold")) {
                disableThreshold = responseBodyJson.optString("disableThreshold", "");
                LOG.debug("HID : disableThreshold found in ResponseBody root (Auth) : {}", disableThreshold);
            } else {
                LOG.warn("HID : disableThreshold not found in either location");
            }

            // Step 7: Set all required fields into Result
            result.addParam(new Param("minDiffChars",     passwordPolicy.optString("minDiffChars", ""),     "string"));
            result.addParam(new Param("minLength",        passwordPolicy.optString("minLength", ""),        "string"));
            result.addParam(new Param("notUserAttribute", passwordPolicy.optString("notUserAttribute", ""), "string"));
            result.addParam(new Param("maxLength",        passwordPolicy.optString("maxLength", ""),        "string"));
            result.addParam(new Param("notSequence",      passwordPolicy.optString("notSequence", ""),      "string"));
            result.addParam(new Param("notOldPassword",   passwordPolicy.optString("notOldPassword", ""),   "string"));
            result.addParam(new Param("disableThreshold", disableThreshold,                                 "string"));

            LOG.debug("HID : GetPasswordPolicyPostProcessor completed successfully");

        } catch (Exception e) {
            LOG.error("HID : Exception in GetPasswordPolicyPostProcessor : {}", e.getMessage(), e);
        }

        return result;
    }
}