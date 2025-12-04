import axios from "axios"

const BASE_URL = "http://localhost:8080/api/v1/lights"

const updateLight = async (id, isOn, brightness) => {
    const resp = await axios.get(`${BASE_URL}?id=${id}&isOn=${isOn}&brightness=${brightness}`);
    return resp.data;
}

const getList = async () => {
    const resp = await axios.get(`${BASE_URL}/list`);
    return resp.data;
}

const getLightById = async (id) => {
    const resp = await axios.get(`${BASE_URL}/${id}`);
    return resp.data;
}

export { updateLight, getList, getLightById }