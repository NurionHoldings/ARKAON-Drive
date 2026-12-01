package kr.nurion.arkaon.drive.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kr.nurion.arkaon.drive.global.travel.TravelAssist
import kr.nurion.arkaon.drive.global.travel.TravelIssue

@Composable
fun TravelAssistCard() {
    val topics = listOf(
        TravelIssue.ARRIVAL to "해외 여행 도움",
        TravelIssue.MAP to "지도 설치 도움",
        TravelIssue.NETWORK to "인터넷이 안 돼",
        TravelIssue.LOCATION to "위치가 안 잡혀",
        TravelIssue.LANGUAGE to "지도 언어 설정",
        TravelIssue.LIVE to "통역이 안 돼",
        TravelIssue.DESTINATION to "목적지 검색 도움",
        TravelIssue.TAXI to "택시 이용 도움",
        TravelIssue.RETURN to "한국으로 돌아왔어"
    )
    var expanded by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(TravelIssue.ARRIVAL) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("해외 현장 도움", style = MaterialTheme.typography.titleLarge)
            Text("인터넷 없이 읽을 수 있는 기본 안내입니다. 실제 환경을 자동 진단하지 않습니다.")
            Text("운전 중에는 안전한 장소에 정차한 후 이용하세요.")
            Box {
                OutlinedButton(onClick = { expanded = true }) {
                    Text(topics.first { it.first == selected }.second)
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    topics.forEach { (issue, label) ->
                        DropdownMenuItem(text = { Text(label) }, onClick = {
                            selected = issue
                            expanded = false
                        })
                    }
                }
            }
            Text(TravelAssist.guidance(selected), style = MaterialTheme.typography.bodyLarge)
        }
    }
}
