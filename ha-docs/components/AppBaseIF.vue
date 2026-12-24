<template>
  <v-expansion-panels multiple>
    <v-expansion-panel v-for="(ifItem, i) in ifs" :key="i">
      <v-expansion-panel-header class="text-subtitle-1"
        >{{ i + 1 }}.{{ ifItem.name }}
        <template v-slot:actions>
          <v-chip :color="getHttpMethodColor(ifItem.httpMethod)">
            <b>{{ ifItem.httpMethod }}</b>
          </v-chip>
          <v-chip>
            {{ ifItem.endpoint }}
          </v-chip>
        </template>
      </v-expansion-panel-header>
      <v-expansion-panel-content class="text-body-2">
        <div>{{ ifItem.description }}</div>
        <br />
        <div>
          <a
            :href="ifItem.url"
            class="post-link"
            target="_blank"
            rel="noopener noreferrer"
            >処理フロー</a
          >はこちら
        </div>
        <h3>リクエストヘッダ</h3>
        <v-simple-table>
          <thead>
            <tr>
              <th>No.</th>
              <th>キー</th>
              <th>設定値</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="(header, i) in ifItem.headers" :key="i">
              <td>{{ i + 1 }}</td>
              <td>{{ header.key }}</td>
              <td>{{ header.value }}</td>
            </tr>
          </tbody>
        </v-simple-table>
        <br />
        <h3>リクエストIF</h3>
        <v-simple-table>
          <thead>
            <tr>
              <th>No.</th>
              <th>項目名(物理名)</th>
              <th>項目名(論理名)</th>
              <th>必須</th>
              <th>型</th>
              <th>Byte</th>
              <th>備考</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="(request, i) in ifItem.request" :key="i">
              <td>{{ i + 1 }}</td>
              <td>{{ request.physicalName }}</td>
              <td>{{ request.logicalName }}</td>
              <td>
                <v-icon role="img" aria-label="必須" v-if="request.required"
                  >mdi-checkbox-blank-circle-outline</v-icon
                >
              </td>
              <td>{{ request.type }}</td>
              <td>{{ request.byte }}</td>
              <td><AppFormattedText :text="request.description" /></td>
            </tr>
          </tbody>
        </v-simple-table>
        <v-divider />
        <br />
        <h3>レスポンスIF</h3>
        <v-simple-table>
          <thead>
            <tr>
              <th>No.</th>
              <th>項目名(物理名)</th>
              <th>項目名(論理名)</th>
              <th>必須</th>
              <th>型</th>
              <th>Byte</th>
              <th>備考</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="(response, i) in ifItem.response" :key="i">
              <td>{{ i + 1 }}</td>
              <td>
                {{ putSpace(response.layer) }}
                {{ response.physicalName }}
              </td>
              <td>{{ response.logicalName }}</td>
              <td>
                <v-icon role="img" aria-label="必須" v-if="response.required"
                  >mdi-checkbox-blank-circle-outline</v-icon
                >
              </td>
              <td>{{ response.type }}</td>
              <td>{{ response.byte }}</td>
              <td><AppFormattedText :text="response.description" /></td>
            </tr>
          </tbody>
        </v-simple-table>
      </v-expansion-panel-content>
    </v-expansion-panel>
  </v-expansion-panels>
</template>
<script>
export default {
  props: {
    ifs: Array,
  },
  methods: {
    getHttpMethodColor: function (httpMethod) {
      if (httpMethod == "GET") {
        return "success";
      } else if (httpMethod == "POST") {
        return "info";
      } else if (httpMethod == "PUT") {
        return "warning";
      } else if (httpMethod == "DELETE") {
        return "error";
      }
      return "secondary";
    },
  },
  computed: {
    putSpace: function () {
      return function (count) {
        let space = "";
        for (var i = 0; i < count; i++) {
          space += "　";
        }
        return space;
      };
    },
  },
};
</script>
