package com.hid.smsdelivery.postprocessor;

import org.apache.commons.lang3.StringUtils;
import java.util.HashMap;
import java.util.Objects;

import org.apache.logging.log4j.Logger;
import org.apache.logging.log4j.LogManager;

import com.hid.smsdelivery.constants.SMSConstants;
import com.hid.smsdelivery.util.SendSMSOTPUtil;

import com.konylabs.middleware.controller.DataControllerRequest;
import com.konylabs.middleware.controller.DataControllerResponse;
import com.konylabs.middleware.common.DataPostProcessor2;
import com.konylabs.middleware.dataobject.Result;
import com.hid.dataclasses.HIDIntServiceDataclass;

public class SMSDeliveryPostProcessor implements DataPostProcessor2 {
	private static final Logger LOG = LogManager
			.getLogger(com.hid.smsdelivery.postprocessor.SMSDeliveryPostProcessor.class);

	String otpDeliveryType = "";

	@Override
	@SuppressWarnings({ "java:S3776", "java:S6541", "java:S1854", "java:S1185", "java:S1192", "java:S1319" })
	public Object execute(Result result, DataControllerRequest request, DataControllerResponse response)
			throws Exception {
		LOG.debug("HID : Inside SMSDeliveryPostProcessor");

		try {
			String errorMsg = Objects.toString(result.getParamValueByName("errorMsg"), "");
			String reason = Objects.toString(result.getParamValueByName("reason"), "");
			String otpServiceFailed = Objects.toString(result.getParamValueByName("OTPServiceFailed"), "");
			otpDeliveryType = Objects.toString(request.getParameter("AuthenticationType"), "");
			LOG.debug("HID : SMSDeliveryPostProcessor --> otpDeliveryType" + otpDeliveryType);
			if (otpDeliveryType == null || otpDeliveryType.isEmpty()) {
				LOG.error("HID: otpDeliveryType is missing. cannot select KMS SMS or Email service.");
				Result result1 = new Result();
				resetResult(result1);
				result1.addErrMsgParam(SMSConstants.GENERIC_ERROR);
				result1.addStringParam("errorMsg", SMSConstants.GENERIC_ERROR);
				result1.addHttpStatusCodeParam(400);
				result1.addOpstatusParam(-1);
				return result1;
			}
			String mainOpstatus = result.getOpstatusParamValue();
			String otpOpstatus = Objects.toString(result.getParamValueByName("opstatus_generateOTP"), "");
			String commOpstatus = Objects
					.toString(result.getParamValueByName("opstatus_getUserCommunicationDetailsPreLogin"), "");
			String httpStatus = Objects.toString(result.getParamValueByName("httpStatusCode"), "");

			boolean isFailed = StringUtils.isEmpty(mainOpstatus) || !StringUtils.isNumeric(mainOpstatus)
					|| Integer.parseInt(mainOpstatus) != 0 ||

					StringUtils.isEmpty(otpOpstatus) || !StringUtils.isNumeric(otpOpstatus)
					|| Integer.parseInt(otpOpstatus) != 0 ||

					StringUtils.isEmpty(commOpstatus) || !StringUtils.isNumeric(commOpstatus)
					|| Integer.parseInt(commOpstatus) != 0 || StringUtils.isEmpty(httpStatus) || !httpStatus.equals("200");

			if (isFailed) {
				LOG.error("HID : Combined service validation failed");
				Result result1 = new Result();
				resetResult(result1);
				result1.addErrMsgParam(SMSConstants.GENERIC_ERROR);
				result1.addStringParam("errorMsg", SMSConstants.GENERIC_ERROR);
				result1.addHttpStatusCodeParam(400);
				result1.addOpstatusParam(-1);
				return result1;
			} else if ("true".equalsIgnoreCase(otpServiceFailed)) {
				LOG.debug("HID : Inside SMSDeliveryPostProcessor OTPServiceFailed");
				Result result2 = new Result();
				resetResult(result2);
				result2.addStringParam("reason", reason);
				result2.addStringParam("errorMsg", errorMsg);
				return result2;
			} else if (!validateAndPopulateReq(request, result)) {
				LOG.debug("HID : Inside SMSDeliveryPostProcessor: OTP/PhonNo is missing");
				Result result3 = new Result();
				resetResult(result3);
				result3.addErrMsgParam(SMSConstants.GENERIC_ERROR);
				result3.addStringParam("errorMsg", SMSConstants.GENERIC_ERROR);
				return result3;
			}
			Result smsResult = smsServiceCall(request, result);
			return mixResult(smsResult);

		} catch (Exception e) {
			LOG.error("HID : Exception in FetchUserDetailsPostprocessor", e);
			result.addErrMsgParam(SMSConstants.GENERIC_ERROR);
			result.addStringParam("errorMsg", SMSConstants.GENERIC_ERROR);
			result.addHttpStatusCodeParam(400);
			result.addOpstatusParam(-1);
			return result;
		}

	}

	private boolean validateAndPopulateReq(DataControllerRequest request, Result result) {
		String phoneNo = Objects.toString(result.getParamValueByName(SMSConstants.PHONE_NUM_PARAM), "");
		String email = Objects.toString(result.getParamValueByName(SMSConstants.EMAIL_ID), "");
		String otp = Objects.toString(result.getParamValueByName(SMSConstants.OTP_PARAM), "");
		if (StringUtils.isEmpty(phoneNo) || StringUtils.isEmpty(otp) || StringUtils.isEmpty(email)) {
			return false;
		}
		request.setAttribute(SMSConstants.PHONE_NUM_PARAM, phoneNo);
		request.setAttribute(SMSConstants.OTP_PARAM, otp);
		request.setAttribute(SMSConstants.EMAIL_ID, email);
		return true;
	}

	private Result mixResult(Result smsResult) {
		Result finalResult = new Result();
		String opstatus = smsResult.getOpstatusParamValue();
		LOG.debug("HID : Inside SMSDeliveryPostProcessor mixResult opstatus:{} ", opstatus);
		LOG.debug("HID : Inside SMSDeliveryPostProcessor smsResult :{} ", smsResult.getAllParams());
		if (StringUtils.isEmpty(opstatus) || !StringUtils.isNumeric(opstatus) || Integer.parseInt(opstatus) != 0) {
			finalResult.addOpstatusParam(-1);
			finalResult.addErrMsgParam("SENDKMSSMS Service Failed");
			finalResult.addStringParam(SMSConstants.OTP_SUCCESS_PARAM, "false");
			return finalResult;
		}
		finalResult.addStringParam(SMSConstants.OTP_SUCCESS_PARAM, "true");
		finalResult.addOpstatusParam(0);
		finalResult.addHttpStatusCodeParam(200);
		return finalResult;
	}

	private Result smsServiceCall(DataControllerRequest request, Result result) {
		String sendOTPMode = "";
		if (otpDeliveryType != null && !otpDeliveryType.isEmpty()
				&& otpDeliveryType.equals(SMSConstants.HID_SMS_AUTH_TYPE)) {
			sendOTPMode = SMSConstants.SEND_KMS_SMS;
		} else {
			sendOTPMode = SMSConstants.SEND_KMS_EML;
		}
		LOG.debug("HID : SMSDeliveryPostProcessor --> sendOTPMode: " + sendOTPMode);

		String serviceName = "";
		String operationName = "";
		Result result1 = new Result();
		HIDIntServiceDataclass serviceData = SendSMSOTPUtil.getHIDServiceDataObject(sendOTPMode);
		if (serviceData != null) {
			serviceName = serviceData.getServiceName();
			operationName = serviceData.getOperationName();
			LOG.debug("HID : SMSDeliveryPostProcessor --->smsServiceCall: serviceName:{} operationName:{}", serviceName,
					operationName);
			try {
				LOG.debug("HID : SMSDeliveryPostProcessor --->Before Calling smsServiceCall");
				result1 = SendSMSOTPUtil.call(serviceName, operationName, request, formHeaderMap(),
						formRequestMap(request, result));
				LOG.debug("HID : SMSDeliveryPostProcessor --->After Calling smsServiceCall");
				LOG.debug("HID : SMSDeliveryPostProcessor --->Send KMS Service Response: Result1" + result1);

			} catch (Exception e) {
				LOG.debug("HID : SMSDeliveryPostProcessor ---> Exception " + e);
				String errorMsg = "Exception while invoking the service " + serviceName + "." + operationName
						+ " with message " + e.getMessage();
				result1.addStringParam("errorMsg", errorMsg);
				result1.addOpstatusParam(-1);
				result1.addHttpStatusCodeParam(401);
				LOG.error(errorMsg);
				e.printStackTrace();
				return result1;
			}
		} else {
			String errorMsg = "Exception while invoking the service " + serviceName + "." + operationName;
			result1.addStringParam("errorMsg", errorMsg);
			result1.addOpstatusParam(-1);
			result1.addHttpStatusCodeParam(401);
			return result1;
		}
		return result1;
	}

	private void resetResult(Result result) {
		result.addStringParam(SMSConstants.OTP_SUCCESS_PARAM, "false");
		result.addOpstatusParam(-1);
		result.addHttpStatusCodeParam(400);
	}

	public HashMap<String, Object> formRequestMap(DataControllerRequest request, Result result) {
		HashMap<String, Object> bodyMap = new HashMap<String, Object>();
		String otp = Objects.toString(request.getAttribute("otp"), "");
		String phoneNumber = Objects.toString(request.getAttribute(SMSConstants.PHONE_NUM_PARAM), "");
		String emailId = Objects.toString(request.getAttribute(SMSConstants.EMAIL_ID), "");
		String purpose = Objects.toString(request.getAttribute("purpose"), SMSConstants.SUBJECT_AUTHENTICATION);
		String content = "otp:" + otp + ", purpose:" + purpose;
		LOG.debug("HID : SMSDeliveryPostProcessor --> Mobile Number" + phoneNumber);
		LOG.debug("HID : SMSDeliveryPostProcessor --> otpDeliveryType: " + otpDeliveryType);
		if (otpDeliveryType != null && !otpDeliveryType.isEmpty()
				&& otpDeliveryType.equals(SMSConstants.HID_SMS_AUTH_TYPE)) {
			bodyMap.put("sendToMobiles", phoneNumber);
			bodyMap.put("content", content);
			bodyMap.put("messageType", SMSConstants.HID_SMSOTP_TEMPLATE);
		} else {	
			bodyMap.put("email", emailId);
			bodyMap.put("additionalContext", content);
			bodyMap.put("emailType", SMSConstants.HID_EMLOTP_TEMPLATE);
		}
		LOG.debug("HID : SMSDeliveryPostProcessor --> bodyMap: " + bodyMap);
		return bodyMap;
	}

	public HashMap<String, Object> formHeaderMap() {
		return new HashMap<String, Object>();
	}

}
