package omniseller.omniseller_be.common.service;

import omniseller.omniseller_be.common.dto.PageResponse;

public interface CrudService<RES, REQ, ID> {

    RES findById(ID id);

    PageResponse<RES> findAll(int page, int size);

    RES create(REQ request);

    RES update(ID id, REQ request);

    void delete(ID id);
}
