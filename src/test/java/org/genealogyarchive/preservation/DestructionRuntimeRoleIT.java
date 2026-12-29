package org.genealogyarchive.preservation;

import org.genealogyarchive.data.ownership.RuntimeRoleServices;
import org.junit.jupiter.api.extension.ExtendWith;

/** Gate C increment C13: {@link DestructionIT} with the services connected as the runtime role, with the adopted privileges only. */
@ExtendWith(RuntimeRoleServices.class)
class DestructionRuntimeRoleIT extends DestructionIT {
}
