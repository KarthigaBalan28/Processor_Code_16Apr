package com.hid.smsdelivery.postprocessor;

import java.util.Objects;

import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.hid.smsdelivery.constants.SMSConstants;
import com.konylabs.middleware.common.DataPostProcessor2;
import com.konylabs.middleware.controller.DataControllerRequest;
import com.konylabs.middleware.controller.DataControllerResponse;
import com.konylabs.middleware.dataobject.Result;

public class FetchUserDetailsPostprocessor implements DataPostProcessor2 {
	private static final Logger LOG = LogManager
			.getLogger(com.hid.smsdelivery.postprocessor.FetchUserDetailsPostprocessor.class);

	@Override
	public Object execute(Result result, DataControllerRequest request, DataControllerResponse response)
			throws Exception {
		LOG.debug("HID : Inside FetchUserDetailsPostprocessor");
		try {
			String opstatus = result.getOpstatusParamValue();
			String phoneNo = Objects.toString(result.getParamValueByName("phone"), "");
			String email = Objects.toString(result.getParamValueByName("email"), "");
			String reason = Objects.toString(result.getParamValueByName("reason"), "");
			if (StringUtils.isEmpty(opstatus) || !StringUtils.isNumeric(opstatus) || Integer.parseInt(opstatus) != 0
					|| StringUtils.isEmpty(phoneNo) || StringUtils.isEmpty(email)) {
				LOG.error("HID : FetchUserDetails service failed");
				request.setAttribute("searchUserErrorMsg", SMSConstants.SEARCH_USER_FAILED);
				request.setAttribute("reason", reason);
				request.setAttribute("searchUserFailed", "true");
				result.addHttpStatusCodeParam(400);
				result.addOpstatusParam(-1);
			} else {
				request.setAttribute("phoneNo", phoneNo);
				request.setAttribute("email", email);
			}
			return result;
		} catch (Exception e) {
			LOG.error("HID : Exception in FetchUserDetailsPostprocessor", e);
			request.setAttribute("searchUserErrorMsg", SMSConstants.SEARCH_USER_FAILED);
			request.setAttribute("searchUserFailed", "true");
			result.addHttpStatusCodeParam(400);
			result.addOpstatusParam(-1);
			return result;
		}
	}
}
