package com.hid.infinityIntegration.preprocessor;

import java.util.HashMap;
import java.util.Objects;

import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.konylabs.middleware.api.OperationData;
import com.konylabs.middleware.api.ServiceRequest;
import com.konylabs.middleware.common.DataPreProcessor2;
import com.konylabs.middleware.controller.DataControllerRequest;
import com.konylabs.middleware.controller.DataControllerResponse;
import com.konylabs.middleware.dataobject.Result;
import com.hid.infinityIntegration.constants.TDSInfinityConstants;

public class TDSTemplatePreProcessor implements DataPreProcessor2 {
	private static final Logger LOG = LogManager
			.getLogger(com.hid.infinityIntegration.preprocessor.TDSTemplatePreProcessor.class);

	@Override
	public boolean execute(HashMap inputMap, DataControllerRequest request, DataControllerResponse response,
			Result result) throws Exception {
		String serviceName = Objects.toString(inputMap.get("serviceName"), "");
		request.setAttribute("username", inputMap.get("username"));
		request.setAttribute("serviceName", serviceName);
		if (StringUtils.isBlank(serviceName)) {
			return true; 
		}
		fetchTDSTemplate(serviceName, request, inputMap);
		return true;
	}

	@SuppressWarnings("unchecked")
	private void fetchTDSTemplate(String serviceName, DataControllerRequest request, HashMap inputMap)
			throws Exception {
		
		try {
			Result res = new Result();
			String service = TDSInfinityConstants.TDS_SERVICE;
			String operation = TDSInfinityConstants.TDS_OPERATION;

			OperationData serviceData = request.getServicesManager().getOperationDataBuilder().withServiceId(service)
					.withOperationId(operation).build();

			ServiceRequest serviceRequest = request.getServicesManager().getRequestBuilder(serviceData)
					.withInputs(getBodyMap(request, inputMap)).withHeaders(getHeadersMap(request)).build();
			res = serviceRequest.invokeServiceAndGetResult();
			String tdsMessage = Objects.toString(res.getParamValueByName("tds"), "");
			if (!StringUtils.isBlank(tdsMessage)) {
				LOG.debug("HID:: Infinity Service returned TDS message");
				request.setAttribute("tds", tdsMessage);
				inputMap.put("tds", tdsMessage);
			}
		} catch (Exception e) {
			LOG.debug("HID:: Infinity Service failed to fetch the TDS message" + e);
		}

	}

	private HashMap<String, Object> getBodyMap(DataControllerRequest request, HashMap inputMap) {
		HashMap<String, Object> bodyMap = new HashMap<String, Object>();
		bodyMap.put("userId", Objects.toString(inputMap.get("username"), null));
		bodyMap.put("serviceName", Objects.toString(inputMap.get("serviceName"), null));
		return bodyMap;
	}

	private HashMap<String, Object> getHeadersMap(DataControllerRequest request) {
		HashMap<String, Object> headerMap = new HashMap<String, Object>();
		return headerMap;
	}

}
