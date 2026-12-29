package org.genealogyarchive.records;

import org.genealogyarchive.data.ownership.RuntimeRoleServices;
import org.junit.jupiter.api.extension.ExtendWith;

/** Gate C increment C13: {@link CaptureContextIT} with the services connected as the runtime role, with the adopted privileges only. */
@ExtendWith(RuntimeRoleServices.class)
class CaptureContextRuntimeRoleIT extends CaptureContextIT {
}
